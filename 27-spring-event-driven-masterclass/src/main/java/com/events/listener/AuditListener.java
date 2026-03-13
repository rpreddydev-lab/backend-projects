package com.events.listener;

import com.events.event.*;
import com.events.model.AuditLog;
import com.events.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * AuditListener — synchronous listener with lowest priority (@Order(3)).
 *
 * Runs LAST among synchronous listeners so it captures the final state
 * after all other listeners (email send, inventory reservation) have run.
 *
 * Writes a comprehensive audit trail to the database for every domain event.
 */
@Component
@Order(3)
public class AuditListener {

    private static final Logger log = LoggerFactory.getLogger(AuditListener.class);

    private final AuditLogRepository auditLogRepository;

    public AuditListener(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        String desc = String.format("Order #%d created by %s for %s x%d (total: %s)",
                event.getOrder().getId(), event.getOrder().getCustomerEmail(),
                event.getOrder().getProductName(), event.getOrder().getQuantity(),
                event.getOrder().getTotalAmount());
        log.info("[AUDIT] {}", desc);
        auditLogRepository.save(new AuditLog("OrderCreated", desc));
    }

    @EventListener
    public void onOrderShipped(OrderShippedEvent event) {
        String desc = String.format("Order #%d shipped — tracking: %s",
                event.getOrder().getId(), event.getTrackingNumber());
        log.info("[AUDIT] {}", desc);
        auditLogRepository.save(new AuditLog("OrderShipped", desc));
    }

    @EventListener
    public void onOrderCancelled(OrderCancelledEvent event) {
        String desc = String.format("Order #%d cancelled — reason: %s",
                event.getOrder().getId(), event.getReason());
        log.info("[AUDIT] {}", desc);
        auditLogRepository.save(new AuditLog("OrderCancelled", desc));
    }

    @EventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        String desc = String.format("User #%d registered: %s (%s)",
                event.getUserId(), event.getFullName(), event.getEmail());
        log.info("[AUDIT] {}", desc);
        auditLogRepository.save(new AuditLog("UserRegistered", desc));
    }

    @EventListener
    public void onPaymentProcessed(PaymentProcessedEvent event) {
        String desc = String.format("Payment %s for order #%d — tx: %s, amount: %s",
                event.getStatus(), event.getOrderId(), event.getTransactionId(), event.getAmount());
        log.info("[AUDIT] {}", desc);
        auditLogRepository.save(new AuditLog("PaymentProcessed", desc));
    }
}
