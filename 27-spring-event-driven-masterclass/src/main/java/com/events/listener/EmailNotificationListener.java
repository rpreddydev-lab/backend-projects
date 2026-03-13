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
 * EmailNotificationListener — synchronous listener with highest priority (@Order(1)).
 *
 * Runs first among all ordered listeners on the same event.
 * Demonstrates how a single component can listen to multiple event types
 * and how @Order controls execution sequence.
 *
 * In production this would send real emails via JavaMailSender / SendGrid.
 */
@Component
@Order(1)
public class EmailNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationListener.class);

    private final AuditLogRepository auditLogRepository;

    public EmailNotificationListener(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * React to OrderCreatedEvent — send order confirmation email.
     *
     * Runs SYNCHRONOUSLY in the publishing thread, inside the same transaction
     * as OrderService.createOrder().
     */
    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("[EMAIL] Sending order confirmation to {} for order #{}",
                event.getOrder().getCustomerEmail(), event.getOrder().getId());
        // Simulate sending email
        auditLogRepository.save(new AuditLog("EmailSent",
                "Order confirmation sent to " + event.getOrder().getCustomerEmail()));
    }

    /**
     * React to OrderShippedEvent — send shipping notification.
     */
    @EventListener
    public void onOrderShipped(OrderShippedEvent event) {
        log.info("[EMAIL] Sending shipment notification to {} — tracking: {}",
                event.getOrder().getCustomerEmail(), event.getTrackingNumber());
        auditLogRepository.save(new AuditLog("EmailSent",
                "Shipment notification sent, tracking=" + event.getTrackingNumber()));
    }

    /**
     * React to OrderCancelledEvent — send cancellation email.
     */
    @EventListener
    public void onOrderCancelled(OrderCancelledEvent event) {
        log.info("[EMAIL] Sending cancellation notice to {} — reason: {}",
                event.getOrder().getCustomerEmail(), event.getReason());
        auditLogRepository.save(new AuditLog("EmailSent",
                "Cancellation email sent for order #" + event.getOrder().getId()));
    }

    /**
     * React to UserRegisteredEvent (POJO event).
     */
    @EventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        log.info("[EMAIL] Sending welcome email to {} ({})", event.getFullName(), event.getEmail());
        auditLogRepository.save(new AuditLog("EmailSent",
                "Welcome email sent to " + event.getEmail()));
    }

    /**
     * React to PaymentProcessedEvent (POJO / PayloadApplicationEvent).
     */
    @EventListener
    public void onPaymentProcessed(PaymentProcessedEvent event) {
        log.info("[EMAIL] Payment {} for order #{}: {}",
                event.getStatus(), event.getOrderId(), event.getTransactionId());
        auditLogRepository.save(new AuditLog("PaymentEmail",
                "Payment receipt sent for tx=" + event.getTransactionId()));
    }
}
