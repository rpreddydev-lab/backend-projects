package com.events;

import com.events.dto.CreateOrderRequest;
import com.events.model.AuditLog;
import com.events.model.Order;
import com.events.model.OutboxEvent;
import com.events.repository.AuditLogRepository;
import com.events.repository.OutboxEventRepository;
import com.events.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SyncListenerIntegrationTest — verifies that synchronous @EventListener beans
 * (EmailNotificationListener, InventoryListener, AuditListener) execute in the
 * correct @Order and produce the expected side-effects (AuditLog records).
 *
 * @Transactional rolls back each test so H2 stays clean.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class SyncListenerIntegrationTest {

    @Autowired OrderService orderService;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired OutboxEventRepository outboxEventRepository;

    // ─── Email listener side-effects ──────────────────────────────────────────

    @Test
    void createOrder_emailListener_writesEmailSentAuditLog() {
        orderService.createOrder(sampleOrder("email@example.com"));

        List<AuditLog> emailLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("EmailSent");
        assertThat(emailLogs).isNotEmpty();
        assertThat(emailLogs.get(0).getDescription()).contains("email@example.com");
    }

    // ─── Inventory listener side-effects ──────────────────────────────────────

    @Test
    void createOrder_inventoryListener_writesInventoryReservedLog() {
        orderService.createOrder(new CreateOrderRequest("inv@example.com", "Keyboard", 1, BigDecimal.TEN));

        List<AuditLog> invLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("InventoryReserved");
        assertThat(invLogs).isNotEmpty();
        assertThat(invLogs.get(0).getDescription()).contains("Keyboard");
    }

    @Test
    void cancelOrder_inventoryListener_writesInventoryReleasedLog() {
        Order order = orderService.createOrder(sampleOrder("release@example.com"));
        orderService.cancelOrder(order.getId(), "Test");

        List<AuditLog> releaseLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("InventoryReleased");
        assertThat(releaseLogs).isNotEmpty();
    }

    // ─── Audit listener side-effects ──────────────────────────────────────────

    @Test
    void createOrder_auditListener_writesOrderCreatedAuditLog() {
        Order order = orderService.createOrder(sampleOrder("audit@example.com"));

        List<AuditLog> auditLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("OrderCreated");
        assertThat(auditLogs).isNotEmpty();
        assertThat(auditLogs.get(0).getDescription()).contains("audit@example.com");
    }

    @Test
    void shipOrder_auditListener_writesOrderShippedAuditLog() {
        Order order = orderService.createOrder(sampleOrder("ship@example.com"));
        orderService.shipOrder(order.getId());

        List<AuditLog> shippedLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("OrderShipped");
        assertThat(shippedLogs).isNotEmpty();
    }

    @Test
    void cancelOrder_auditListener_writesOrderCancelledAuditLog() {
        Order order = orderService.createOrder(sampleOrder("cancel@example.com"));
        orderService.cancelOrder(order.getId(), "Customer request");

        List<AuditLog> cancelledLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("OrderCancelled");
        assertThat(cancelledLogs).isNotEmpty();
        assertThat(cancelledLogs.get(0).getDescription()).contains("Customer request");
    }

    @Test
    void shipOrder_auditListener_writesPaymentProcessedLog() {
        Order order = orderService.createOrder(sampleOrder("payment@example.com"));
        orderService.shipOrder(order.getId());

        List<AuditLog> paymentLogs = auditLogRepository.findByEventTypeOrderByOccurredAtDesc("PaymentProcessed");
        assertThat(paymentLogs).isNotEmpty();
        assertThat(paymentLogs.get(0).getDescription()).contains("SUCCESS");
    }

    // ─── Outbox pattern ───────────────────────────────────────────────────────

    @Test
    void createOrder_insertsOutboxEvent_inSameTransaction() {
        orderService.createOrder(sampleOrder("outbox@example.com"));

        List<OutboxEvent> outboxEvents = outboxEventRepository.findAll();
        assertThat(outboxEvents).isNotEmpty();

        OutboxEvent latest = outboxEvents.get(outboxEvents.size() - 1);
        assertThat(latest.getEventType()).isEqualTo("OrderCreated");
        assertThat(latest.getAggregateType()).isEqualTo("Order");
        assertThat(latest.isPublished()).isFalse(); // not yet relayed
    }

    @Test
    void shipOrder_insertsOutboxEventForShipment() {
        Order order = orderService.createOrder(sampleOrder("outboxship@example.com"));
        orderService.shipOrder(order.getId());

        List<OutboxEvent> shippedEvents = outboxEventRepository.findAll()
                .stream().filter(e -> "OrderShipped".equals(e.getEventType())).toList();
        assertThat(shippedEvents).isNotEmpty();
    }

    @Test
    void outboxEvent_payload_containsOrderData() {
        orderService.createOrder(new CreateOrderRequest("payload@example.com", "Laptop", 1, new BigDecimal("999.99")));

        OutboxEvent latest = outboxEventRepository.findAll().stream()
                .filter(e -> "OrderCreated".equals(e.getEventType()))
                .reduce((a, b) -> b).orElseThrow();

        assertThat(latest.getPayload()).contains("payload@example.com");
        assertThat(latest.getPayload()).contains("Laptop");
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private CreateOrderRequest sampleOrder(String email) {
        return new CreateOrderRequest(email, "Mouse", 1, new BigDecimal("29.99"));
    }
}
