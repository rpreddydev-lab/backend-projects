package com.kafka.masterclass.model;

import java.time.LocalDateTime;

/**
 * Payment event — separate topic, demonstrates independent consumer groups.
 */
public class PaymentEvent {

    private String paymentId;
    private String orderId;
    private String customerId;
    private double amount;
    private String currency;
    private PaymentStatus status;
    private String provider;           // STRIPE, PAYPAL, etc.
    private LocalDateTime processedAt;

    public PaymentEvent() {
        this.processedAt = LocalDateTime.now();
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final PaymentEvent e = new PaymentEvent();
        public Builder paymentId(String v)   { e.paymentId = v; return this; }
        public Builder orderId(String v)     { e.orderId = v; return this; }
        public Builder customerId(String v)  { e.customerId = v; return this; }
        public Builder amount(double v)      { e.amount = v; return this; }
        public Builder currency(String v)    { e.currency = v; return this; }
        public Builder status(PaymentStatus v){ e.status = v; return this; }
        public Builder provider(String v)    { e.provider = v; return this; }
        public PaymentEvent build()          { return e; }
    }

    public String getPaymentId()             { return paymentId; }
    public void   setPaymentId(String v)     { this.paymentId = v; }
    public String getOrderId()               { return orderId; }
    public void   setOrderId(String v)       { this.orderId = v; }
    public String getCustomerId()            { return customerId; }
    public void   setCustomerId(String v)    { this.customerId = v; }
    public double getAmount()                { return amount; }
    public void   setAmount(double v)        { this.amount = v; }
    public String getCurrency()              { return currency; }
    public void   setCurrency(String v)      { this.currency = v; }
    public PaymentStatus getStatus()         { return status; }
    public void   setStatus(PaymentStatus v) { this.status = v; }
    public String getProvider()              { return provider; }
    public void   setProvider(String v)      { this.provider = v; }
    public LocalDateTime getProcessedAt()    { return processedAt; }
    public void   setProcessedAt(LocalDateTime v){ this.processedAt = v; }
}
