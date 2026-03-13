package com.events.event;

import com.events.model.Order;
import org.springframework.context.ApplicationEvent;

/**
 * OrderCancelledEvent — published when an order is cancelled.
 *
 * Reason string allows listeners to differentiate between customer-requested
 * cancellations and system-initiated ones (e.g. payment failure).
 */
public class OrderCancelledEvent extends ApplicationEvent {

    private final Order order;
    private final String reason;

    public OrderCancelledEvent(Object source, Order order, String reason) {
        super(source);
        this.order = order;
        this.reason = reason;
    }

    public Order getOrder()   { return order; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return "OrderCancelledEvent{orderId=" + order.getId() + ", reason=" + reason + "}";
    }
}
