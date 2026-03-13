package com.saga.event;

import java.time.Instant;

/** Compensation event published when an order is cancelled/rolled back. */
public class OrderCancelledEvent {

    private String eventId;
    private String orderId;
    private String correlationId;
    private String reason;
    private Instant occurredAt = Instant.now();

    public OrderCancelledEvent() {}

    public OrderCancelledEvent(String eventId, String orderId, String correlationId, String reason) {
        this.eventId = eventId;
        this.orderId = orderId;
        this.correlationId = correlationId;
        this.reason = reason;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
