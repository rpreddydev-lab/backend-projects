package com.cqrs;

import com.cqrs.application.command.PlaceOrderCommand;
import com.cqrs.application.handler.PlaceOrderCommandHandler;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.domain.model.Order;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.domain.repository.OrderRepository;
import com.cqrs.infrastructure.eventstore.EventStore;
import com.cqrs.infrastructure.eventstore.StoredEvent;
import com.cqrs.infrastructure.eventstore.StoredEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * CommandHandlerTest — integration tests for the command side.
 *
 * Uses @SpringBootTest with H2 in-memory database.
 * Tests verify that command handlers:
 *   1. Persist the write model correctly
 *   2. Append events to the EventStore
 *   3. Enforce business rule violations
 *   4. Produce correct state transitions
 */
@SpringBootTest
@Transactional
class CommandHandlerTest {

    @Autowired CommandBus commandBus;
    @Autowired OrderRepository orderRepository;
    @Autowired StoredEventRepository storedEventRepository;
    @Autowired EventStore eventStore;

    private static final String ORDER_ID    = "order-001";
    private static final String CUSTOMER_ID = "customer-123";
    private static final String EMAIL       = "alice@example.com";

    private List<OrderItem> sampleItems() {
        return List.of(
                new OrderItem("prod-1", "Laptop",  1, new BigDecimal("999.99")),
                new OrderItem("prod-2", "Mouse",   2, new BigDecimal("29.99"))
        );
    }

    @BeforeEach
    void setUp() {
        storedEventRepository.deleteAll();
        orderRepository.deleteAll();
    }

    // ─── PlaceOrderCommandHandler ─────────────────────────────────────────────

    @Test
    void placeOrder_persistsOrderInWriteModel() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(order.getItems()).hasSize(2);
    }

    @Test
    void placeOrder_appendsEventToEventStore() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        List<StoredEvent> events = eventStore.loadEvents(ORDER_ID);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getEventType()).isEqualTo("OrderPlacedEvent");
        assertThat(events.get(0).getSequenceNumber()).isEqualTo(0L);
    }

    @Test
    void placeOrder_computesTotalAmountCorrectly() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        // 999.99 + 2 * 29.99 = 1059.97
        assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("1059.97"));
    }

    @Test
    void placeOrder_duplicateId_throwsException() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        assertThatThrownBy(() ->
                commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    // ─── ConfirmOrderCommandHandler ───────────────────────────────────────────

    @Test
    void confirmOrder_transitionsToPending_CONFIRMED() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand(ORDER_ID));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void confirmOrder_appendsSecondEventToStore() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand(ORDER_ID));

        List<StoredEvent> events = eventStore.loadEvents(ORDER_ID);
        assertThat(events).hasSize(2);
        assertThat(events.get(1).getEventType()).isEqualTo("OrderConfirmedEvent");
        assertThat(events.get(1).getSequenceNumber()).isEqualTo(1L);
    }

    @Test
    void confirmOrder_nonExistent_throwsException() {
        assertThatThrownBy(() ->
                commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand("no-such-order")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    // ─── ShipOrderCommandHandler ──────────────────────────────────────────────

    @Test
    void shipOrder_transitionsTo_SHIPPED() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new com.cqrs.application.command.ShipOrderCommand(ORDER_ID, "TRACK-999"));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void shipOrder_pendingOrder_throwsIllegalState() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        assertThatThrownBy(() ->
                commandBus.dispatch(new com.cqrs.application.command.ShipOrderCommand(ORDER_ID, "TRACK-X")))
                .isInstanceOf(IllegalStateException.class);
    }

    // ─── CancelOrderCommandHandler ────────────────────────────────────────────

    @Test
    void cancelOrder_transitionsTo_CANCELLED() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.CancelOrderCommand(ORDER_ID, "Changed mind"));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancelOrder_shippedOrder_throwsIllegalState() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new com.cqrs.application.command.ShipOrderCommand(ORDER_ID, "TRK-1"));

        assertThatThrownBy(() ->
                commandBus.dispatch(new com.cqrs.application.command.CancelOrderCommand(ORDER_ID, "Too late")))
                .isInstanceOf(IllegalStateException.class);
    }

    // ─── AddOrderItemCommandHandler ───────────────────────────────────────────

    @Test
    void addOrderItem_increaseItemCount() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.AddOrderItemCommand(ORDER_ID,
                new OrderItem("prod-3", "Keyboard", 1, new BigDecimal("79.99"))));

        Order order = orderRepository.findById(ORDER_ID).orElseThrow();
        assertThat(order.getItems()).hasSize(3);
    }

    // ─── Event sequence ───────────────────────────────────────────────────────

    @Test
    void fullLifecycle_producesOrderedEvents() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new com.cqrs.application.command.ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new com.cqrs.application.command.ShipOrderCommand(ORDER_ID, "TRK-007"));

        List<StoredEvent> events = eventStore.loadEvents(ORDER_ID);
        assertThat(events).hasSize(3);
        assertThat(events).extracting(StoredEvent::getEventType)
                .containsExactly("OrderPlacedEvent", "OrderConfirmedEvent", "OrderShippedEvent");
    }
}
