package com.saga.event;

import java.time.Instant;

/** Result of the inventory reservation step. */
public class InventoryResultEvent {

    private String eventId;
    private String orderId;
    private String correlationId;
    private boolean success;
    private String failureReason;
    private String reservationId;
    private Instant occurredAt = Instant.now();

    public InventoryResultEvent() {}

    public InventoryResultEvent(String eventId, String orderId, String correlationId,
                                 boolean success, String reservationId, String failureReason) {
        this.eventId = eventId;
        this.orderId = orderId;
        this.correlationId = correlationId;
        this.success = success;
        this.reservationId = reservationId;
        this.failureReason = failureReason;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public String getReservationId() { return reservationId; }
    public void setReservationId(String reservationId) { this.reservationId = reservationId; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
