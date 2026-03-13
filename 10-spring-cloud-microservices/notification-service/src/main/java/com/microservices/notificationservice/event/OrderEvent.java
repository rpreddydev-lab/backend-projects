package com.microservices.notificationservice.event;

import java.math.BigDecimal;
import java.time.Instant;

/** Mirror of order-service OrderEvent — deserialized from Kafka. */
public class OrderEvent {

    public enum Type {
        ORDER_PLACED, ORDER_CONFIRMED, ORDER_CANCELLED, ORDER_SHIPPED, ORDER_DELIVERED
    }

    private String eventId;
    private Type eventType;
    private String orderReference;
    private String customerId;
    private String productCode;
    private Integer quantity;
    private BigDecimal totalAmount;
    private String status;
    private Instant occurredAt;

    public OrderEvent() {}

    public String getEventId()            { return eventId; }
    public void setEventId(String v)      { this.eventId = v; }
    public Type getEventType()            { return eventType; }
    public void setEventType(Type v)      { this.eventType = v; }
    public String getOrderReference()     { return orderReference; }
    public void setOrderReference(String v){ this.orderReference = v; }
    public String getCustomerId()         { return customerId; }
    public void setCustomerId(String v)   { this.customerId = v; }
    public String getProductCode()        { return productCode; }
    public void setProductCode(String v)  { this.productCode = v; }
    public Integer getQuantity()          { return quantity; }
    public void setQuantity(Integer v)    { this.quantity = v; }
    public BigDecimal getTotalAmount()    { return totalAmount; }
    public void setTotalAmount(BigDecimal v){ this.totalAmount = v; }
    public String getStatus()             { return status; }
    public void setStatus(String v)       { this.status = v; }
    public Instant getOccurredAt()        { return occurredAt; }
    public void setOccurredAt(Instant v)  { this.occurredAt = v; }
}
