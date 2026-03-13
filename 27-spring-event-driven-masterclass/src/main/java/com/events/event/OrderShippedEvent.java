package com.events.event;

import com.events.model.Order;
import org.springframework.context.ApplicationEvent;

/**
 * OrderShippedEvent — published when an order transitions to SHIPPED status.
 *
 * Includes tracking number so listeners can notify the customer immediately.
 */
public class OrderShippedEvent extends ApplicationEvent {

    private final Order order;
    private final String trackingNumber;

    public OrderShippedEvent(Object source, Order order, String trackingNumber) {
        super(source);
        this.order = order;
        this.trackingNumber = trackingNumber;
    }

    public Order getOrder()              { return order; }
    public String getTrackingNumber()    { return trackingNumber; }

    @Override
    public String toString() {
        return "OrderShippedEvent{orderId=" + order.getId() + ", tracking=" + trackingNumber + "}";
    }
}
