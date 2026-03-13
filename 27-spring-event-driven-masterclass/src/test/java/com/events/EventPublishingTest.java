package com.events;

import com.events.dto.CreateOrderRequest;
import com.events.event.OrderCancelledEvent;
import com.events.event.OrderCreatedEvent;
import com.events.event.OrderShippedEvent;
import com.events.event.PaymentProcessedEvent;
import com.events.event.UserRegisteredEvent;
import com.events.model.Order;
import com.events.service.OrderService;
import com.events.service.UserService;
import com.events.dto.RegisterUserRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * EventPublishingTest — verifies correct event publication using
 * {@link RecordApplicationEvents} and {@link ApplicationEvents}.
 *
 * @RecordApplicationEvents causes Spring to capture every ApplicationEvent
 * (including PayloadApplicationEvent wrapping POJOs) published during the test.
 * ApplicationEvents is injected per-test-method.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@RecordApplicationEvents
@Transactional
class EventPublishingTest {

    @Autowired OrderService orderService;
    @Autowired UserService  userService;
    @Autowired ApplicationEvents applicationEvents;

    // ─── OrderCreatedEvent ────────────────────────────────────────────────────

    @Test
    void createOrder_publishes_OrderCreatedEvent() {
        orderService.createOrder(sampleOrder("alice@example.com"));

        long count = applicationEvents.stream(OrderCreatedEvent.class).count();
        assertThat(count).isEqualTo(1);
    }

    @Test
    void createOrder_event_containsCorrectCustomerEmail() {
        orderService.createOrder(sampleOrder("bob@example.com"));

        OrderCreatedEvent event = applicationEvents.stream(OrderCreatedEvent.class)
                .findFirst().orElseThrow();
        assertThat(event.getOrder().getCustomerEmail()).isEqualTo("bob@example.com");
    }

    @Test
    void createOrder_event_containsCorrectProductAndQuantity() {
        orderService.createOrder(new CreateOrderRequest("c@e.com", "Laptop", 3, new BigDecimal("2999.97")));

        OrderCreatedEvent event = applicationEvents.stream(OrderCreatedEvent.class)
                .findFirst().orElseThrow();
        assertThat(event.getOrder().getProductName()).isEqualTo("Laptop");
        assertThat(event.getOrder().getQuantity()).isEqualTo(3);
    }

    // ─── OrderShippedEvent ────────────────────────────────────────────────────

    @Test
    void shipOrder_publishes_OrderShippedEvent() {
        Order order = orderService.createOrder(sampleOrder("ship@example.com"));
        applicationEvents.clear(); // clear events from createOrder

        orderService.shipOrder(order.getId());

        assertThat(applicationEvents.stream(OrderShippedEvent.class).count()).isEqualTo(1);
    }

    @Test
    void shipOrder_also_publishes_PaymentProcessedEvent() {
        Order order = orderService.createOrder(sampleOrder("pay@example.com"));
        applicationEvents.clear();

        orderService.shipOrder(order.getId());

        assertThat(applicationEvents.stream(PaymentProcessedEvent.class).count()).isEqualTo(1);

        PaymentProcessedEvent payEvent = applicationEvents.stream(PaymentProcessedEvent.class)
                .findFirst().orElseThrow();
        assertThat(payEvent.getStatus()).isEqualTo(PaymentProcessedEvent.Status.SUCCESS);
        assertThat(payEvent.getOrderId()).isEqualTo(order.getId());
    }

    @Test
    void shippedEvent_containsTrackingNumber() {
        Order order = orderService.createOrder(sampleOrder("track@example.com"));
        applicationEvents.clear();

        orderService.shipOrder(order.getId());

        OrderShippedEvent shippedEvent = applicationEvents.stream(OrderShippedEvent.class)
                .findFirst().orElseThrow();
        assertThat(shippedEvent.getTrackingNumber()).startsWith("TRK-");
    }

    // ─── OrderCancelledEvent ──────────────────────────────────────────────────

    @Test
    void cancelOrder_publishes_OrderCancelledEvent() {
        Order order = orderService.createOrder(sampleOrder("cancel@example.com"));
        applicationEvents.clear();

        orderService.cancelOrder(order.getId(), "Test cancellation");

        assertThat(applicationEvents.stream(OrderCancelledEvent.class).count()).isEqualTo(1);
    }

    @Test
    void cancelledEvent_containsReason() {
        Order order = orderService.createOrder(sampleOrder("reason@example.com"));
        applicationEvents.clear();

        orderService.cancelOrder(order.getId(), "Out of stock");

        OrderCancelledEvent event = applicationEvents.stream(OrderCancelledEvent.class)
                .findFirst().orElseThrow();
        assertThat(event.getReason()).isEqualTo("Out of stock");
    }

    // ─── UserRegisteredEvent ──────────────────────────────────────────────────

    @Test
    void registerUser_publishes_UserRegisteredEvent() {
        userService.register(new RegisterUserRequest("user@example.com", "Jane", "Doe"));

        assertThat(applicationEvents.stream(UserRegisteredEvent.class).count()).isEqualTo(1);
    }

    @Test
    void userRegisteredEvent_containsCorrectEmail() {
        userService.register(new RegisterUserRequest("jane@example.com", "Jane", "Smith"));

        UserRegisteredEvent event = applicationEvents.stream(UserRegisteredEvent.class)
                .findFirst().orElseThrow();
        assertThat(event.getEmail()).isEqualTo("jane@example.com");
        assertThat(event.getFullName()).isEqualTo("Jane Smith");
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private CreateOrderRequest sampleOrder(String email) {
        return new CreateOrderRequest(email, "Mouse", 2, new BigDecimal("59.98"));
    }
}
