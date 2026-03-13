package com.events.event;

/**
 * PaymentProcessedEvent — demonstrates the generic {@code PayloadApplicationEvent}
 * style: no need to extend ApplicationEvent; just publish any POJO and listen
 * with {@code @EventListener(PaymentProcessedEvent.class)}.
 *
 * This is the modern (Spring 4.2+) recommended approach for simple value objects.
 */
public class PaymentProcessedEvent {

    public enum Status { SUCCESS, FAILED, REFUNDED }

    private final Long orderId;
    private final String transactionId;
    private final Status status;
    private final java.math.BigDecimal amount;

    public PaymentProcessedEvent(Long orderId, String transactionId,
                                 Status status, java.math.BigDecimal amount) {
        this.orderId = orderId;
        this.transactionId = transactionId;
        this.status = status;
        this.amount = amount;
    }

    public Long getOrderId()          { return orderId; }
    public String getTransactionId()  { return transactionId; }
    public Status getStatus()         { return status; }
    public java.math.BigDecimal getAmount() { return amount; }

    @Override
    public String toString() {
        return "PaymentProcessedEvent{orderId=" + orderId + ", tx=" + transactionId
                + ", status=" + status + ", amount=" + amount + "}";
    }
}
