package com.kafka.masterclass.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Core domain event published to the 'orders' topic.
 *
 * Design notes:
 *  - Uses a plain POJO (no Lombok — Java 25 compatible)
 *  - Includes messageId for consumer-side idempotency
 *  - correlationId enables end-to-end distributed tracing
 */
public class OrderEvent {

    private String messageId;          // UUID — idempotency key
    private String correlationId;      // trace/span propagation
    private String orderId;
    private String customerId;
    private String productId;
    private int quantity;
    private double price;
    private OrderStatus status;
    private String region;

    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    private int retryCount;
    private Map<String, String> metadata = new HashMap<>();

    public OrderEvent() {
        this.messageId = UUID.randomUUID().toString();
        this.createdAt = LocalDateTime.now();
    }

    // ── Fluent builder ──────────────────────────────────────────────────────

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final OrderEvent event = new OrderEvent();

        public Builder orderId(String v)      { event.orderId = v; return this; }
        public Builder customerId(String v)   { event.customerId = v; return this; }
        public Builder productId(String v)    { event.productId = v; return this; }
        public Builder quantity(int v)        { event.quantity = v; return this; }
        public Builder price(double v)        { event.price = v; return this; }
        public Builder status(OrderStatus v)  { event.status = v; return this; }
        public Builder region(String v)       { event.region = v; return this; }
        public Builder correlationId(String v){ event.correlationId = v; return this; }
        public Builder metadata(Map<String, String> v) { event.metadata = v; return this; }
        public Builder retryCount(int v)      { event.retryCount = v; return this; }
        public OrderEvent build()             { return event; }
    }

    // ── Getters / Setters ───────────────────────────────────────────────────

    public String getMessageId()              { return messageId; }
    public void   setMessageId(String v)      { this.messageId = v; }

    public String getCorrelationId()          { return correlationId; }
    public void   setCorrelationId(String v)  { this.correlationId = v; }

    public String getOrderId()                { return orderId; }
    public void   setOrderId(String v)        { this.orderId = v; }

    public String getCustomerId()             { return customerId; }
    public void   setCustomerId(String v)     { this.customerId = v; }

    public String getProductId()              { return productId; }
    public void   setProductId(String v)      { this.productId = v; }

    public int    getQuantity()               { return quantity; }
    public void   setQuantity(int v)          { this.quantity = v; }

    public double getPrice()                  { return price; }
    public void   setPrice(double v)          { this.price = v; }

    public OrderStatus getStatus()            { return status; }
    public void   setStatus(OrderStatus v)    { this.status = v; }

    public String getRegion()                 { return region; }
    public void   setRegion(String v)         { this.region = v; }

    public LocalDateTime getCreatedAt()       { return createdAt; }
    public void   setCreatedAt(LocalDateTime v){ this.createdAt = v; }

    public int    getRetryCount()             { return retryCount; }
    public void   setRetryCount(int v)        { this.retryCount = v; }

    public Map<String, String> getMetadata()  { return metadata; }
    public void   setMetadata(Map<String, String> v) { this.metadata = v; }

    @Override
    public String toString() {
        return "OrderEvent{orderId=" + orderId + ", status=" + status
                + ", customerId=" + customerId + ", messageId=" + messageId + "}";
    }
}
