package com.cqrs.domain.event;

import com.cqrs.cqrs.DomainEvent;
import com.cqrs.domain.model.OrderItem;
import com.cqrs.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OrderPlacedEvent — raised when a new order is successfully created.
 *
 * Projections listen to this event to create the read-model record.
 * The EventStore persists this to maintain an immutable audit log.
 */
public class OrderPlacedEvent implements DomainEvent {

    private final String orderId;
    private final String customerId;
    private final String customerEmail;
    private final List<OrderItem> items;
    private final BigDecimal totalAmount;
    private final LocalDateTime placedAt;

    public OrderPlacedEvent(String orderId, String customerId, String customerEmail,
                             List<OrderItem> items, BigDecimal totalAmount) {
        this.orderId       = orderId;
        this.customerId    = customerId;
        this.customerEmail = customerEmail;
        this.items         = List.copyOf(items);
        this.totalAmount   = totalAmount;
        this.placedAt      = LocalDateTime.now();
    }

    @Override public String getAggregateId() { return orderId; }
    @Override public String getEventType()   { return "OrderPlacedEvent"; }

    public String getOrderId()        { return orderId; }
    public String getCustomerId()     { return customerId; }
    public String getCustomerEmail()  { return customerEmail; }
    public List<OrderItem> getItems() { return items; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public LocalDateTime getPlacedAt() { return placedAt; }
}
