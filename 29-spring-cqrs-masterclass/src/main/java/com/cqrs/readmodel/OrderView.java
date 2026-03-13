package com.cqrs.readmodel;

import com.cqrs.domain.model.OrderStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OrderView — denormalized read model for individual order details.
 *
 * This is a PROJECTION — it is built and maintained by listening to
 * domain events. It is optimized for the most common query patterns:
 *   - "Get order by ID"
 *   - "Get all orders for a customer"
 *   - "Get orders by status"
 *
 * Key differences from the write model (Order):
 *   - Flat, denormalized (no joins needed for common queries)
 *   - Stores computed/derived fields (itemCount, latestTrackingNumber)
 *   - Updated asynchronously in response to domain events
 *   - Can be rebuilt from scratch by replaying the EventStore
 */
@Entity
@Table(name = "order_views",
       indexes = {
           @Index(name = "idx_view_customer",  columnList = "customerId"),
           @Index(name = "idx_view_status",    columnList = "status")
       })
public class OrderView {

    @Id
    private String orderId;

    private String customerId;
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private BigDecimal totalAmount;
    private int itemCount;
    private String latestTrackingNumber;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected OrderView() {}

    public OrderView(String orderId, String customerId, String customerEmail,
                     BigDecimal totalAmount, int itemCount) {
        this.orderId       = orderId;
        this.customerId    = customerId;
        this.customerEmail = customerEmail;
        this.status        = OrderStatus.PENDING;
        this.totalAmount   = totalAmount;
        this.itemCount     = itemCount;
        this.createdAt     = LocalDateTime.now();
        this.updatedAt     = LocalDateTime.now();
    }

    // ─── Projection update methods ────────────────────────────────────────────

    public void markConfirmed() {
        this.status    = OrderStatus.CONFIRMED;
        this.updatedAt = LocalDateTime.now();
    }

    public void markShipped(String trackingNumber) {
        this.status                 = OrderStatus.SHIPPED;
        this.latestTrackingNumber   = trackingNumber;
        this.updatedAt              = LocalDateTime.now();
    }

    public void markCancelled() {
        this.status    = OrderStatus.CANCELLED;
        this.updatedAt = LocalDateTime.now();
    }

    public void markDelivered() {
        this.status    = OrderStatus.DELIVERED;
        this.updatedAt = LocalDateTime.now();
    }

    public void incrementItemCount() {
        this.itemCount++;
        this.updatedAt = LocalDateTime.now();
    }

    // ─── Getters ──────────────────────────────────────────────────────────────

    public String getOrderId()                  { return orderId; }
    public String getCustomerId()               { return customerId; }
    public String getCustomerEmail()            { return customerEmail; }
    public OrderStatus getStatus()              { return status; }
    public BigDecimal getTotalAmount()          { return totalAmount; }
    public int getItemCount()                   { return itemCount; }
    public String getLatestTrackingNumber()     { return latestTrackingNumber; }
    public LocalDateTime getCreatedAt()         { return createdAt; }
    public LocalDateTime getUpdatedAt()         { return updatedAt; }
}
