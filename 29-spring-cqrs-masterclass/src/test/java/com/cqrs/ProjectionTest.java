package com.cqrs;

import com.cqrs.application.command.*;
import com.cqrs.cqrs.CommandBus;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.model.OrderStatus;
import com.cqrs.readmodel.OrderView;
import com.cqrs.readmodel.OrderViewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * ProjectionTest — verifies that domain events are correctly projected
 * into the OrderView read model.
 *
 * Since @EventListener is synchronous by default in Spring, the projection
 * runs in the same transaction as the command handler, so OrderView is
 * immediately visible in the same test transaction.
 */
@SpringBootTest
@Transactional
class ProjectionTest {

    @Autowired CommandBus commandBus;
    @Autowired OrderViewRepository orderViewRepository;

    private static final String ORDER_ID    = "proj-order-001";
    private static final String CUSTOMER_ID = "cust-proj-001";
    private static final String EMAIL       = "bob@example.com";

    private List<OrderItem> sampleItems() {
        return List.of(
                new OrderItem("prod-A", "Widget",  3, new BigDecimal("10.00")),
                new OrderItem("prod-B", "Gadget",  1, new BigDecimal("50.00"))
        );
    }

    @BeforeEach
    void setUp() {
        orderViewRepository.deleteAll();
    }

    @Test
    void afterPlaceOrder_orderViewIsCreated() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        OrderView view = orderViewRepository.findById(ORDER_ID).orElseThrow();
        assertThat(view.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(view.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(view.getCustomerEmail()).isEqualTo(EMAIL);
        assertThat(view.getStatus()).isEqualTo(OrderStatus.PENDING);
        // 3 * 10 + 50 = 80
        assertThat(view.getTotalAmount()).isEqualByComparingTo(new BigDecimal("80.00"));
        assertThat(view.getItemCount()).isEqualTo(2);
        assertThat(view.getCreatedAt()).isNotNull();
    }

    @Test
    void afterConfirmOrder_orderViewShowsConfirmed() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));

        OrderView view = orderViewRepository.findById(ORDER_ID).orElseThrow();
        assertThat(view.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(view.getUpdatedAt()).isNotNull();
    }

    @Test
    void afterShipOrder_trackingNumberPopulated() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new ConfirmOrderCommand(ORDER_ID));
        commandBus.dispatch(new ShipOrderCommand(ORDER_ID, "TRACK-ABC-123"));

        OrderView view = orderViewRepository.findById(ORDER_ID).orElseThrow();
        assertThat(view.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(view.getLatestTrackingNumber()).isEqualTo("TRACK-ABC-123");
    }

    @Test
    void afterCancelOrder_statusIsCancelled() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new CancelOrderCommand(ORDER_ID, "Customer requested"));

        OrderView view = orderViewRepository.findById(ORDER_ID).orElseThrow();
        assertThat(view.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void afterAddItem_itemCountIncremented() {
        commandBus.dispatch(new PlaceOrderCommand(ORDER_ID, CUSTOMER_ID, EMAIL, sampleItems()));

        int countBefore = orderViewRepository.findById(ORDER_ID).orElseThrow().getItemCount();

        commandBus.dispatch(new AddOrderItemCommand(ORDER_ID,
                new OrderItem("prod-C", "Cable", 2, new BigDecimal("9.99"))));

        OrderView view = orderViewRepository.findById(ORDER_ID).orElseThrow();
        assertThat(view.getItemCount()).isEqualTo(countBefore + 1);
    }

    @Test
    void findByCustomer_returnsAllOrders() {
        commandBus.dispatch(new PlaceOrderCommand("order-x1", CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new PlaceOrderCommand("order-x2", CUSTOMER_ID, EMAIL, sampleItems()));

        java.util.List<OrderView> views = orderViewRepository.findByCustomerIdOrderByCreatedAtDesc(CUSTOMER_ID);
        assertThat(views).hasSize(2);
        assertThat(views).extracting(OrderView::getCustomerId)
                .containsOnly(CUSTOMER_ID);
    }

    @Test
    void findByStatus_filtersByStatus() {
        commandBus.dispatch(new PlaceOrderCommand("order-s1", CUSTOMER_ID, EMAIL, sampleItems()));
        commandBus.dispatch(new PlaceOrderCommand("order-s2", "other-cust", "other@ex.com", sampleItems()));
        commandBus.dispatch(new ConfirmOrderCommand("order-s2"));

        java.util.List<OrderView> pending = orderViewRepository.findByStatusOrderByCreatedAtDesc(OrderStatus.PENDING);
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).getOrderId()).isEqualTo("order-s1");

        java.util.List<OrderView> confirmed = orderViewRepository.findByStatusOrderByCreatedAtDesc(OrderStatus.CONFIRMED);
        assertThat(confirmed).hasSize(1);
        assertThat(confirmed.get(0).getOrderId()).isEqualTo("order-s2");
    }
}
