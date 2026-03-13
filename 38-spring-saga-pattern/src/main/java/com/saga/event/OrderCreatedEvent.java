package com.saga.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published when an order is created and the saga starts.
 * Triggers the payment step (choreography) or is the first orchestrator input.
 */
public class OrderCreatedEvent {

    private String eventId;
    private String orderId;
    private String correlationId;
    private String customerId;
    private String productId;
    private int quantity;
    private BigDecimal amount;
    private Instant occurredAt = Instant.now();

    public OrderCreatedEvent() {}

    public OrderCreatedEvent(String eventId, String orderId, String correlationId,
                              String customerId, String productId, int quantity, BigDecimal amount) {
        this.eventId = eventId;
        this.orderId = orderId;
        this.correlationId = correlationId;
        this.customerId = customerId;
        this.productId = productId;
        this.quantity = quantity;
        this.amount = amount;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
