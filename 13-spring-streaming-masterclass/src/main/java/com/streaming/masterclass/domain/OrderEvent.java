package com.streaming.masterclass.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a live order event flowing through the system.
 * Used for SSE order-stream endpoint and RSocket streaming demos.
 */
public class OrderEvent {

    public enum Status { CREATED, VALIDATED, PROCESSING, SHIPPED, DELIVERED, CANCELLED }

    private String orderId;
    private String customerId;
    private String productId;
    private int quantity;
    private BigDecimal totalAmount;
    private Status status;
    private String message;
    private Instant timestamp;

    public OrderEvent() {}

    public OrderEvent(String orderId, String customerId, String productId,
                      int quantity, BigDecimal totalAmount, Status status) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.productId = productId;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = status;
        this.timestamp = Instant.now();
    }

    // Getters & Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
