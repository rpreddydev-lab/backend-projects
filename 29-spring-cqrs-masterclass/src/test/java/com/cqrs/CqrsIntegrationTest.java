package com.cqrs;

import com.cqrs.application.command.*;
import com.cqrs.application.query.*;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.cqrs.QueryBus;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import com.cqrs.infrastructure.eventstore.StoredEvent;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * CqrsIntegrationTest — end-to-end CQRS integration tests.
 *
 * Verifies the complete flow: Command → CommandHandler → Domain Model → EventStore
 *                                                     → ApplicationEventPublisher
 *                                                     → OrderProjection → OrderView
 *                                      Query → QueryHandler → OrderView / EventStore
 */
@SpringBootTest
@Transactional
@DisplayName("CQRS Integration Tests")
class CqrsIntegrationTest {

    @Autowired CommandBus          commandBus;
    @Autowired QueryBus            queryBus;
    @Autowired OrderRepository     orderRepository;
    @Autowired OrderViewRepository orderViewRepository;
    @Autowired EventStore          eventStore;

    private static final String ORDER_ID    = "int-order-001";
    private static final String CUSTOMER_ID = "int-cust-001";
    private static final String EMAIL       = "charlie@example.com";

    private List<OrderItem> baseItems() {
        return List.of(
                new OrderItem("prod-1", "Headphones",  1, new BigDecimal("199.99")),
                new OrderItem("prod-2", "USB Hub",     1, new BigDecimal("39.99"))
        );
    }

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        orderViewRepository.deleteAll();
    }

    // ─── Full happy-path lifecycle ────────────────────────────────────────────

    @Test
    @DisplayName("Full lifecycle: place → confirm → ship — write and read models stay in sync")
    void fullLifecycle_placeConfirmShip() {
        // 1. Place
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));

        Order   write = orderRepository.findById(ORDER_ID).orElseThrow();
        OrderView read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(write.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(read.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(read.getTotalAmount()).isEqualByComparingTo(new BigDecimal("239.98"));

        // 2. Confirm
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));

        write = orderRepository.findById(ORDER_ID).orElseThrow();
        read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(write.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(read.getStatus()).isEqualTo(OrderStatus.CONFIRMED);

        // 3. Ship
        commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "TRK-INT-001"));

        write = orderRepository.findById(ORDER_ID).orElseThrow();
        read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(write.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(read.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(read.getLatestTrackingNumber()).isEqualTo("TRK-INT-001");
    }

    @Test
    @DisplayName("Full lifecycle: place → cancel — write and read models stay in sync")
    void fullLifecycle_placeAndCancel() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new CancelOrderCommand(ORDER_ID, "Integration test cancel"));

        Order     write = orderRepository.findById(ORDER_ID).orElseThrow();
        OrderView read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(write.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(read.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    // ─── EventStore sequence integrity ───────────────────────────────────────

    @Test
    @DisplayName("EventStore sequence numbers are strictly increasing per aggregate")
    void eventStore_sequenceNumbersAreStrictlyIncreasing() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "TRK-SEQ"));

        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery(ORDER_ID));
        assertThat(history).hasSize(3);

        for (int i = 0; i < history.size(); i++) {
            assertThat(history.get(i).getSequenceNumber()).isEqualTo((long) i);
        }
    }

    @Test
    @DisplayName("EventStore stores correct event types for each command")
    void eventStore_correctEventTypesStored() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "TRK-EVT"));

        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery(ORDER_ID));
        assertThat(history).extracting(StoredEvent::getEventType)
                .containsExactly("OrderPlacedEvent", "OrderConfirmedEvent", "OrderShippedEvent");
    }

    @Test
    @DisplayName("EventStore is isolated per aggregate — different aggregates don't share sequences")
    void eventStore_isolatedPerAggregate() {
        commandBus.dispatch(new PlaceOrderCommand("agg-1", CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new PlaceOrderCommand("agg-2", CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new ConfirmOrderCommand("agg-1"));

        List<StoredEvent> agg1Events = queryBus.dispatch(new GetOrderEventHistoryQuery("agg-1"));
        List<StoredEvent> agg2Events = queryBus.dispatch(new GetOrderEventHistoryQuery("agg-2"));

        assertThat(agg1Events).hasSize(2);
        assertThat(agg2Events).hasSize(1);

        // Both aggregates start their sequence from 0
        assertThat(agg1Events.get(0).getSequenceNumber()).isEqualTo(0L);
        assertThat(agg2Events.get(0).getSequenceNumber()).isEqualTo(0L);
    }

    // ─── Command/Query bus routing ────────────────────────────────────────────

    @Test
    @DisplayName("CommandBus routes each command to the correct handler")
    void commandBus_routesCorrectly() {
        // PlaceOrderCommand → PlaceOrderCommandHandler
        assertThatCode(() ->
                commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems())))
                .doesNotThrowAnyException();

        // ConfirmOrderCommand → ConfirmOrderCommandHandler
        assertThatCode(() ->
                commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("QueryBus routes each query to the correct handler")
    void queryBus_routesCorrectly() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));

        // GetOrderByIdQuery → GetOrderByIdQueryHandler
        OrderView byId = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));
        assertThat(byId).isNotNull();

        // GetOrdersByCustomerQuery → GetOrdersByCustomerQueryHandler
        List<OrderView> byCustomer = queryBus.dispatch(new GetOrdersByCustomerQuery(CUSTOMER_ID));
        assertThat(byCustomer).hasSize(1);

        // GetOrdersByStatusQuery → GetOrdersByStatusQueryHandler
        List<OrderView> byStatus = queryBus.dispatch(new GetOrdersByStatusQuery(OrderStatus.PENDING));
        assertThat(byStatus).isNotEmpty();

        // GetOrderEventHistoryQuery → GetOrderEventHistoryQueryHandler
        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery(ORDER_ID));
        assertThat(history).hasSize(1);
    }

    // ─── Read model completeness ──────────────────────────────────────────────

    @Test
    @DisplayName("Read model totals match write model totals after place")
    void readModel_totalAmountMatchesWriteModel() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));

        Order     write = orderRepository.findById(ORDER_ID).orElseThrow();
        OrderView read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(read.getTotalAmount()).isEqualByComparingTo(write.getTotalAmount());
    }

    @Test
    @DisplayName("Read model item count matches write model items after addItem")
    void readModel_itemCountMatchesWriteModel() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new AddOrderItemCommand(ORDER_ID,
                new OrderItem("prod-x", "Extra", 1, new BigDecimal("9.99"))));

        Order     write = orderRepository.findById(ORDER_ID).orElseThrow();
        OrderView read  = queryBus.dispatch(new GetOrderByIdQuery(ORDER_ID));

        assertThat(read.getItemCount()).isEqualTo(write.getItems().size());
    }

    // ─── Idempotency and validation ───────────────────────────────────────────

    @Test
    @DisplayName("Placing order with duplicate ID is rejected")
    void placeOrder_duplicateId_isRejected() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));

        assertThatThrownBy(() ->
                commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Shipping a pending (unconfirmed) order is rejected")
    void shipPendingOrder_isRejected() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));

        assertThatThrownBy(() ->
                commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "BAD-TRK")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Cancelling a shipped order is rejected")
    void cancelShippedOrder_isRejected() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, baseItems()));
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "TRK-NOPE"));

        assertThatThrownBy(() ->
                commandBus.dispatch(new CancelOrderCommand(ORDER_ID, "Can't cancel shipped")))
                .isInstanceOf(IllegalStateException.class);
    }
}
