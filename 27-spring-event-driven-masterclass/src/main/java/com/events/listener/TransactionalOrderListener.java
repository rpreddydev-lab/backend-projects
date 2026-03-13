package com.events.listener;

import com.events.event.OrderCancelledEvent;
import com.events.event.OrderCreatedEvent;
import com.events.event.OrderShippedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * TransactionalOrderListener — demonstrates {@code @TransactionalEventListener}.
 *
 * Unlike @EventListener (which fires immediately when publishEvent() is called),
 * @TransactionalEventListener fires at a specific transaction lifecycle phase:
 *
 * ┌─────────────────┬──────────────────────────────────────────────────────────┐
 * │ BEFORE_COMMIT   │ Fires just before the transaction commits.               │
 * │                 │ Can still abort the tx by throwing an exception.          │
 * ├─────────────────┼──────────────────────────────────────────────────────────┤
 * │ AFTER_COMMIT    │ (DEFAULT) Fires only after a successful commit.           │
 * │                 │ Safe to send notifications — data IS in the DB.           │
 * ├─────────────────┼──────────────────────────────────────────────────────────┤
 * │ AFTER_ROLLBACK  │ Fires after the transaction rolls back.                   │
 * │                 │ Use for compensating actions / cleanup.                   │
 * ├─────────────────┼──────────────────────────────────────────────────────────┤
 * │ AFTER_COMPLETION│ Fires after either commit or rollback.                    │
 * └─────────────────┴──────────────────────────────────────────────────────────┘
 *
 * NOTE: If the handler itself runs inside a NEW transaction it must be annotated
 * with {@code @Transactional(propagation = REQUIRES_NEW)}.
 */
@Component
public class TransactionalOrderListener {

    private static final Logger log = LoggerFactory.getLogger(TransactionalOrderListener.class);

    /**
     * AFTER_COMMIT — fires only after the order is durably saved to the DB.
     * This is the safest phase to trigger external integrations (webhooks, Kafka).
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreatedAfterCommit(OrderCreatedEvent event) {
        log.info("[TX:AFTER_COMMIT] Order #{} confirmed in DB — notifying external systems",
                event.getOrder().getId());
        // In production: publish to Kafka, call webhook, etc.
    }

    /**
     * BEFORE_COMMIT — fires just before the commit.
     * Useful for last-minute validation or synchronous external checks.
     * Throwing an exception here WILL roll back the transaction.
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onOrderCreatedBeforeCommit(OrderCreatedEvent event) {
        log.info("[TX:BEFORE_COMMIT] Performing pre-commit checks for order #{}",
                event.getOrder().getId());
        // Example: fraud check, stock availability from external system
        // throw new RuntimeException("Fraud detected!"); — would roll back the entire tx
    }

    /**
     * AFTER_ROLLBACK — compensation action when order creation fails.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void onOrderCreatedRolledBack(OrderCreatedEvent event) {
        log.warn("[TX:AFTER_ROLLBACK] Order creation was rolled back — compensating for {}",
                event.getOrder().getCustomerEmail());
        // Compensation: release any pre-allocated resources, notify customer, etc.
    }

    /**
     * AFTER_COMMIT on OrderShippedEvent.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderShippedAfterCommit(OrderShippedEvent event) {
        log.info("[TX:AFTER_COMMIT] Shipment confirmed for order #{} — tracking: {}",
                event.getOrder().getId(), event.getTrackingNumber());
    }

    /**
     * AFTER_COMMIT on OrderCancelledEvent.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCancelledAfterCommit(OrderCancelledEvent event) {
        log.info("[TX:AFTER_COMMIT] Cancellation confirmed for order #{} — processing refund",
                event.getOrder().getId());
    }
}
