package com.cqrs.domain.event;

import com.cqrs.cqrs.DomainEvent;

import java.time.LocalDateTime;

/** Raised when an item is added to a PENDING order. */
public class OrderItemAddedEvent implements DomainEvent {

    private final String orderId;
    private final String productId;
    private final String productName;
    private final int quantity;
    private final LocalDateTime addedAt;

    public OrderItemAddedEvent(String orderId, String productId, String productName, int quantity) {
        this.orderId     = orderId;
        this.productId   = productId;
        this.productName = productName;
        this.quantity    = quantity;
        this.addedAt     = LocalDateTime.now();
    }

    @Override public String getAggregateId() { return orderId; }
    @Override public String getEventType()   { return "OrderItemAddedEvent"; }

    public String getOrderId()      { return orderId; }
    public String getProductId()    { return productId; }
    public String getProductName()  { return productName; }
    public int getQuantity()        { return quantity; }
    public LocalDateTime getAddedAt() { return addedAt; }
}
