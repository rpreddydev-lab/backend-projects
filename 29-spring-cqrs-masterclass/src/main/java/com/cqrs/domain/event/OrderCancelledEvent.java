package com.cqrs.domain.event;

import com.cqrs.cqrs.DomainEvent;

import java.time.LocalDateTime;

/** Raised when an order is cancelled. */
public class OrderCancelledEvent implements DomainEvent {

    private final String orderId;
    private final String customerId;
    private final String reason;
    private final LocalDateTime cancelledAt;

    public OrderCancelledEvent(String orderId, String customerId, String reason) {
        this.orderId      = orderId;
        this.customerId   = customerId;
        this.reason       = reason;
        this.cancelledAt  = LocalDateTime.now();
    }

    @Override public String getAggregateId() { return orderId; }
    @Override public String getEventType()   { return "OrderCancelledEvent"; }

    public String getOrderId()              { return orderId; }
    public String getCustomerId()           { return customerId; }
    public String getReason()               { return reason; }
    public LocalDateTime getCancelledAt()   { return cancelledAt; }
}
