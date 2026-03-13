package com.cqrs.domain.event;

import com.cqrs.cqrs.DomainEvent;

import java.time.LocalDateTime;

/** Raised when an order transitions from PENDING → CONFIRMED. */
public class OrderConfirmedEvent implements DomainEvent {

    private final String orderId;
    private final String customerId;
    private final LocalDateTime confirmedAt;

    public OrderConfirmedEvent(String orderId, String customerId) {
        this.orderId      = orderId;
        this.customerId   = customerId;
        this.confirmedAt  = LocalDateTime.now();
    }

    @Override public String getAggregateId() { return orderId; }
    @Override public String getEventType()   { return "OrderConfirmedEvent"; }

    public String getOrderId()           { return orderId; }
    public String getCustomerId()        { return customerId; }
    public LocalDateTime getConfirmedAt(){ return confirmedAt; }
}
