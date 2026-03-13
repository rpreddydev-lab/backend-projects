package com.microservices.orderservice.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Domain event published to Kafka when an order changes state.
 *
 * <p>This event is published via Spring Cloud Stream's functional programming model:
 * <pre>
 *   Supplier&lt;Message&lt;OrderEvent&gt;&gt; orderEvents()
 * </pre>
 * bound to the {@code order-events} Kafka topic.
 *
 * <p>Downstream services (notification-service) subscribe to this topic
 * using a Spring Cloud Stream consumer function.
 */
public class OrderEvent {

    public enum Type {
        ORDER_PLACED,
        ORDER_CONFIRMED,
        ORDER_CANCELLED,
        ORDER_SHIPPED,
        ORDER_DELIVERED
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

    public OrderEvent(Type type, String orderReference, String customerId,
                      String productCode, Integer quantity,
                      BigDecimal totalAmount, String status) {
        this.eventId        = java.util.UUID.randomUUID().toString();
        this.eventType      = type;
        this.orderReference = orderReference;
        this.customerId     = customerId;
        this.productCode    = productCode;
        this.quantity       = quantity;
        this.totalAmount    = totalAmount;
        this.status         = status;
        this.occurredAt     = Instant.now();
    }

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
