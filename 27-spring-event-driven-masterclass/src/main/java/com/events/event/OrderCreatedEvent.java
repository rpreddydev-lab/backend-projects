package com.events.event;

import com.events.model.Order;
import org.springframework.context.ApplicationEvent;

/**
 * OrderCreatedEvent — published synchronously when a new order is persisted.
 *
 * Extends {@link ApplicationEvent} (classic Spring style) so that we can
 * demonstrate both the classic and the generic {@link org.springframework.context.PayloadApplicationEvent}
 * style side-by-side.
 *
 * Listeners:
 * - EmailNotificationListener (sync, @Order(1)) — sends confirmation email
 * - InventoryListener (sync, @Order(2))          — reserves stock
 * - AuditListener (sync, @Order(3))              — writes audit log
 * - TransactionalOrderListener (AFTER_COMMIT)    — safe post-tx notification
 * - AsyncNotificationListener (@Async)           — non-blocking push notification
 */
public class OrderCreatedEvent extends ApplicationEvent {

    private final Order order;

    public OrderCreatedEvent(Object source, Order order) {
        super(source);
        this.order = order;
    }

    public Order getOrder() { return order; }

    @Override
    public String toString() {
        return "OrderCreatedEvent{orderId=" + order.getId() + ", customer=" + order.getCustomerEmail() + "}";
    }
}
