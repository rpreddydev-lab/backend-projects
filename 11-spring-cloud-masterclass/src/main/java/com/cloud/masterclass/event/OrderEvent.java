package com.cloud.masterclass.event;

import com.cloud.masterclass.model.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * OrderEvent — the canonical event payload published to:
 * <ul>
 *   <li><strong>Kafka (MSK)</strong> — {@code orders} topic for event-driven consumers</li>
 *   <li><strong>SQS</strong> — serialised as JSON for decoupled async processing</li>
 *   <li><strong>SNS</strong> — status-change notifications for downstream subscribers</li>
 * </ul>
 *
 * <p>This class is deliberately serialisable as JSON (Jackson) with no framework deps
 * so it can be shared across services or published to any messaging system.
 *
 * <p>Event sourcing pattern: every state change creates a new immutable event.
 * The event log in Kafka acts as the source of truth.
 */
public class OrderEvent {

    // Event metadata
    private String eventId;         // UUID of this specific event
    private String eventType;       // ORDER_CREATED, ORDER_STATUS_CHANGED, ORDER_CANCELLED ...
    private Instant eventTimestamp;
    private String sourceService;   // which service emitted this event

    // Order data snapshot at event time
    private String orderReference;
    private String customerId;
    private String customerEmail;
    private String productName;
    private Integer quantity;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private OrderStatus previousStatus; // null for ORDER_CREATED events
    private String invoiceS3Key;

    // ---------------------------------------------------------------
    // Event type constants — avoids magic strings
    // ---------------------------------------------------------------

    public static final String TYPE_ORDER_CREATED         = "ORDER_CREATED";
    public static final String TYPE_ORDER_STATUS_CHANGED  = "ORDER_STATUS_CHANGED";
    public static final String TYPE_ORDER_CANCELLED       = "ORDER_CANCELLED";
    public static final String TYPE_INVOICE_UPLOADED      = "INVOICE_UPLOADED";

    // ---------------------------------------------------------------
    // Constructor (used by Jackson for deserialization)
    // ---------------------------------------------------------------
    public OrderEvent() {}

    // ---------------------------------------------------------------
    // Builder
    // ---------------------------------------------------------------

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String eventId;
        private String eventType;
        private Instant eventTimestamp = Instant.now();
        private String sourceService = "cloud-masterclass";
        private String orderReference;
        private String customerId;
        private String customerEmail;
        private String productName;
        private Integer quantity;
        private BigDecimal totalAmount;
        private OrderStatus status;
        private OrderStatus previousStatus;
        private String invoiceS3Key;

        public Builder eventId(String v)              { this.eventId = v; return this; }
        public Builder eventType(String v)            { this.eventType = v; return this; }
        public Builder eventTimestamp(Instant v)      { this.eventTimestamp = v; return this; }
        public Builder sourceService(String v)        { this.sourceService = v; return this; }
        public Builder orderReference(String v)       { this.orderReference = v; return this; }
        public Builder customerId(String v)           { this.customerId = v; return this; }
        public Builder customerEmail(String v)        { this.customerEmail = v; return this; }
        public Builder productName(String v)          { this.productName = v; return this; }
        public Builder quantity(Integer v)            { this.quantity = v; return this; }
        public Builder totalAmount(BigDecimal v)      { this.totalAmount = v; return this; }
        public Builder status(OrderStatus v)          { this.status = v; return this; }
        public Builder previousStatus(OrderStatus v)  { this.previousStatus = v; return this; }
        public Builder invoiceS3Key(String v)         { this.invoiceS3Key = v; return this; }

        public OrderEvent build() {
            OrderEvent e = new OrderEvent();
            e.eventId = eventId; e.eventType = eventType;
            e.eventTimestamp = eventTimestamp; e.sourceService = sourceService;
            e.orderReference = orderReference; e.customerId = customerId;
            e.customerEmail = customerEmail; e.productName = productName;
            e.quantity = quantity; e.totalAmount = totalAmount;
            e.status = status; e.previousStatus = previousStatus;
            e.invoiceS3Key = invoiceS3Key;
            return e;
        }
    }

    // ---------------------------------------------------------------
    // Getters & Setters (needed by Jackson)
    // ---------------------------------------------------------------

    public String getEventId()               { return eventId; }
    public void setEventId(String v)         { this.eventId = v; }
    public String getEventType()             { return eventType; }
    public void setEventType(String v)       { this.eventType = v; }
    public Instant getEventTimestamp()       { return eventTimestamp; }
    public void setEventTimestamp(Instant v) { this.eventTimestamp = v; }
    public String getSourceService()         { return sourceService; }
    public void setSourceService(String v)   { this.sourceService = v; }
    public String getOrderReference()        { return orderReference; }
    public void setOrderReference(String v)  { this.orderReference = v; }
    public String getCustomerId()            { return customerId; }
    public void setCustomerId(String v)      { this.customerId = v; }
    public String getCustomerEmail()         { return customerEmail; }
    public void setCustomerEmail(String v)   { this.customerEmail = v; }
    public String getProductName()           { return productName; }
    public void setProductName(String v)     { this.productName = v; }
    public Integer getQuantity()             { return quantity; }
    public void setQuantity(Integer v)       { this.quantity = v; }
    public BigDecimal getTotalAmount()       { return totalAmount; }
    public void setTotalAmount(BigDecimal v) { this.totalAmount = v; }
    public OrderStatus getStatus()           { return status; }
    public void setStatus(OrderStatus v)     { this.status = v; }
    public OrderStatus getPreviousStatus()   { return previousStatus; }
    public void setPreviousStatus(OrderStatus v) { this.previousStatus = v; }
    public String getInvoiceS3Key()          { return invoiceS3Key; }
    public void setInvoiceS3Key(String v)    { this.invoiceS3Key = v; }
}
