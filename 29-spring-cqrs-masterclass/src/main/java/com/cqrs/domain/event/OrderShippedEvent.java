package com.cqrs.domain.event;

import com.cqrs.cqrs.DomainEvent;

import java.time.LocalDateTime;

/** Raised when an order transitions from CONFIRMED → SHIPPED. */
public class OrderShippedEvent implements DomainEvent {

    private final String orderId;
    private final String trackingNumber;
    private final LocalDateTime shippedAt;

    public OrderShippedEvent(String orderId, String trackingNumber) {
        this.orderId        = orderId;
        this.trackingNumber = trackingNumber;
        this.shippedAt      = LocalDateTime.now();
    }

    @Override public String getAggregateId() { return orderId; }
    @Override public String getEventType()   { return "OrderShippedEvent"; }

    public String getOrderId()          { return orderId; }
    public String getTrackingNumber()   { return trackingNumber; }
    public LocalDateTime getShippedAt() { return shippedAt; }
}
