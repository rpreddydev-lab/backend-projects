package com.cqrs;

import com.cqrs.application.command.*;
import com.cqrs.application.query.*;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.cqrs.QueryBus;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.infrastructure.eventstore.StoredEvent;
import com.cqrs.readmodel.OrderView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * QueryHandlerTest — verifies that QueryBus routes to the correct handler
 * and returns accurate results from the read model and EventStore.
 */
@SpringBootTest
@Transactional
class QueryHandlerTest {

    @Autowired CommandBus commandBus;
    @Autowired QueryBus   queryBus;

    private static final String CUSTOMER_A  = "cust-A";
    private static final String CUSTOMER_B  = "cust-B";

    private List<OrderItem> items() {
        return List.of(
                new OrderItem("p1", "Product One", 1, new BigDecimal("100.00")),
                new OrderItem("p2", "Product Two", 2, new BigDecimal("25.50"))
        );
    }

    @BeforeEach
    void setup() {
        // Seeded per test; @Transactional rolls back after each test.
    }

    // ─── GetOrderByIdQuery ────────────────────────────────────────────────────

    @Test
    void getOrderById_returnsOrderView() {
        commandBus.dispatch(new PlaceOrderCommand("q-order-1", CUSTOMER_A, "a@ex.com", items()));

        OrderView view = queryBus.dispatch(new GetOrderByIdQuery("q-order-1"));
        assertThat(view).isNotNull();
        assertThat(view.getOrderId()).isEqualTo("q-order-1");
        assertThat(view.getCustomerId()).isEqualTo(CUSTOMER_A);
        assertThat(view.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void getOrderById_notFound_returnsNull() {
        OrderView view = queryBus.dispatch(new GetOrderByIdQuery("does-not-exist"));
        assertThat(view).isNull();
    }

    // ─── GetOrdersByCustomerQuery ─────────────────────────────────────────────

    @Test
    void getOrdersByCustomer_returnsAllOrdersForThatCustomer() {
        commandBus.dispatch(new PlaceOrderCommand("q-c1-1", CUSTOMER_A, "a@ex.com", items()));
        commandBus.dispatch(new PlaceOrderCommand("q-c1-2", CUSTOMER_A, "a@ex.com", items()));
        commandBus.dispatch(new PlaceOrderCommand("q-c2-1", CUSTOMER_B, "b@ex.com", items()));

        List<OrderView> results = queryBus.dispatch(new GetOrdersByCustomerQuery(CUSTOMER_A));
        assertThat(results).hasSize(2);
        assertThat(results).extracting(OrderView::getCustomerId).containsOnly(CUSTOMER_A);
    }

    @Test
    void getOrdersByCustomer_noOrders_returnsEmpty() {
        List<OrderView> results = queryBus.dispatch(new GetOrdersByCustomerQuery("ghost-customer"));
        assertThat(results).isEmpty();
    }

    // ─── GetOrdersByStatusQuery ───────────────────────────────────────────────

    @Test
    void getOrdersByStatus_filtersByStatus() {
        commandBus.dispatch(new PlaceOrderCommand("st-order-1", CUSTOMER_A, "a@ex.com", items()));
        commandBus.dispatch(new PlaceOrderCommand("st-order-2", CUSTOMER_B, "b@ex.com", items()));
        commandBus.dispatch(new ConfirmOrderCommand("st-order-2"));

        List<OrderView> pending = queryBus.dispatch(new GetOrdersByStatusQuery(OrderStatus.PENDING));
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).getOrderId()).isEqualTo("st-order-1");

        List<OrderView> confirmed = queryBus.dispatch(new GetOrdersByStatusQuery(OrderStatus.CONFIRMED));
        assertThat(confirmed).hasSize(1);
        assertThat(confirmed.get(0).getOrderId()).isEqualTo("st-order-2");
    }

    // ─── GetOrderEventHistoryQuery ────────────────────────────────────────────

    @Test
    void getEventHistory_returnsEventsInSequenceOrder() {
        commandBus.dispatch(new PlaceOrderCommand("hist-1", CUSTOMER_A, "a@ex.com", items()));
        commandBus.dispatch(new ConfirmOrderCommand("hist-1"));
        commandBus.dispatch(new ShipOrderCommand("hist-1", "TRK-XYZ"));

        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery("hist-1"));
        assertThat(history).hasSize(3);
        assertThat(history).extracting(StoredEvent::getSequenceNumber)
                .containsExactly(0L, 1L, 2L);
        assertThat(history).extracting(StoredEvent::getEventType)
                .containsExactly("OrderPlacedEvent", "OrderConfirmedEvent", "OrderShippedEvent");
    }

    @Test
    void getEventHistory_noEvents_returnsEmptyList() {
        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery("no-events"));
        assertThat(history).isEmpty();
    }

    @Test
    void getEventHistory_eachEventHasAggregateId() {
        commandBus.dispatch(new PlaceOrderCommand("hist-2", CUSTOMER_A, "a@ex.com", items()));
        commandBus.dispatch(new ConfirmOrderCommand("hist-2"));

        List<StoredEvent> history = queryBus.dispatch(new GetOrderEventHistoryQuery("hist-2"));
        assertThat(history).extracting(StoredEvent::getAggregateId)
                .containsOnly("hist-2");
    }
}
