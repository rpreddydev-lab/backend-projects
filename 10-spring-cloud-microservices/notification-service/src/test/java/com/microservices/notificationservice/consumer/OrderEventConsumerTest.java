package com.microservices.notificationservice.consumer;

import com.microservices.notificationservice.event.OrderEvent;
import com.microservices.notificationservice.service.NotificationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import java.math.BigDecimal;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link OrderEventConsumer}.
 *
 * Spring Cloud Stream concepts exercised:
 * - Functional consumer model: Consumer<Message<OrderEvent>> and Consumer<OrderEvent>
 * - Each bean name maps to a Spring Cloud Stream binding (handleOrderEvent-in-0)
 * - Kafka message headers are accessed via Message.getHeaders()
 * - On exception: consumer re-throws so the Stream framework retries → DLT
 * - Micrometer counters (notifications.processed, notifications.errors) are
 *   validated using SimpleMeterRegistry
 */
@ExtendWith(MockitoExtension.class)
class OrderEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    private OrderEventConsumer consumer;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        consumer = new OrderEventConsumer(notificationService, meterRegistry);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private OrderEvent event(OrderEvent.Type type, String ref) {
        OrderEvent e = new OrderEvent();
        e.setEventType(type);
        e.setOrderReference(ref);
        e.setCustomerId("CUST-001");
        e.setProductCode("SKU-A");
        e.setQuantity(1);
        e.setTotalAmount(new BigDecimal("10.00"));
        e.setStatus(type.name());
        return e;
    }

    private Message<OrderEvent> message(OrderEvent event) {
        return MessageBuilder.withPayload(event)
                .setHeader("eventType", event.getEventType().name())
                .setHeader("orderRef", event.getOrderReference())
                .build();
    }

    // ── handleOrderEvent (Message<OrderEvent> consumer) ───────────────────────

    @Test
    @DisplayName("handleOrderEvent — ORDER_PLACED → delegates to sendOrderPlacedEmail")
    void handleOrderEvent_orderPlaced_delegates() {
        OrderEvent e = event(OrderEvent.Type.ORDER_PLACED, "ORD-001");
        consumer.handleOrderEvent().accept(message(e));

        verify(notificationService).sendOrderPlacedEmail(e);
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @DisplayName("handleOrderEvent — ORDER_CONFIRMED → delegates to sendOrderConfirmedEmail")
    void handleOrderEvent_orderConfirmed_delegates() {
        OrderEvent e = event(OrderEvent.Type.ORDER_CONFIRMED, "ORD-002");
        consumer.handleOrderEvent().accept(message(e));

        verify(notificationService).sendOrderConfirmedEmail(e);
    }

    @Test
    @DisplayName("handleOrderEvent — ORDER_SHIPPED → delegates to sendOrderShippedEmail")
    void handleOrderEvent_orderShipped_delegates() {
        OrderEvent e = event(OrderEvent.Type.ORDER_SHIPPED, "ORD-003");
        consumer.handleOrderEvent().accept(message(e));

        verify(notificationService).sendOrderShippedEmail(e);
    }

    @Test
    @DisplayName("handleOrderEvent — ORDER_DELIVERED → delegates to sendOrderDeliveredEmail")
    void handleOrderEvent_orderDelivered_delegates() {
        OrderEvent e = event(OrderEvent.Type.ORDER_DELIVERED, "ORD-004");
        consumer.handleOrderEvent().accept(message(e));

        verify(notificationService).sendOrderDeliveredEmail(e);
    }

    @Test
    @DisplayName("handleOrderEvent — processedCounter incremented on success")
    void handleOrderEvent_success_incrementsProcessedCounter() {
        OrderEvent e = event(OrderEvent.Type.ORDER_PLACED, "ORD-005");
        consumer.handleOrderEvent().accept(message(e));

        double count = meterRegistry.counter("notifications.processed").count();
        assertThat(count).isEqualTo(1.0);
    }

    @Test
    @DisplayName("handleOrderEvent — notification failure → re-throws for DLT retry, increments error counter")
    void handleOrderEvent_notificationThrows_rethrowsAndIncrementsErrorCounter() {
        OrderEvent e = event(OrderEvent.Type.ORDER_PLACED, "ORD-006");
        doThrow(new RuntimeException("SMTP down")).when(notificationService).sendOrderPlacedEmail(e);

        Consumer<Message<OrderEvent>> handler = consumer.handleOrderEvent();

        assertThatThrownBy(() -> handler.accept(message(e)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Notification processing failed");

        double errorCount = meterRegistry.counter("notifications.errors").count();
        assertThat(errorCount).isEqualTo(1.0);
    }

    // ── handleOrderCancelled (OrderEvent consumer) ────────────────────────────

    @Test
    @DisplayName("handleOrderCancelled — ORDER_CANCELLED → delegates to sendOrderCancelledEmail")
    void handleOrderCancelled_cancelledEvent_delegates() {
        OrderEvent e = event(OrderEvent.Type.ORDER_CANCELLED, "ORD-007");
        consumer.handleOrderCancelled().accept(e);

        verify(notificationService).sendOrderCancelledEmail(e);
    }

    @Test
    @DisplayName("handleOrderCancelled — non-CANCELLED event type → does nothing")
    void handleOrderCancelled_nonCancelledEvent_ignored() {
        OrderEvent e = event(OrderEvent.Type.ORDER_PLACED, "ORD-008");
        consumer.handleOrderCancelled().accept(e);

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("handleOrderCancelled — processedCounter incremented on success")
    void handleOrderCancelled_success_incrementsProcessedCounter() {
        OrderEvent e = event(OrderEvent.Type.ORDER_CANCELLED, "ORD-009");
        consumer.handleOrderCancelled().accept(e);

        double count = meterRegistry.counter("notifications.processed").count();
        assertThat(count).isEqualTo(1.0);
    }

    // ── Using assertThat is in scope via static import from AssertJ
    // (double-check): no direct import needed as it comes from Assertions.*
    private static <T> org.assertj.core.api.AbstractDoubleAssert<?> assertThat(double actual) {
        return org.assertj.core.api.Assertions.assertThat(actual);
    }
}
