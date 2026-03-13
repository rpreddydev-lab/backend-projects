package com.events.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Order — aggregate root that also supports Spring Data domain events.
 *
 * Domain events registered via {@link #registerEvent(Object)} are published
 * by Spring Data AFTER the entity is saved (via @DomainEvents /
 * @AfterDomainEventsPublication lifecycle callbacks).
 *
 * We intentionally use a transient list so the events are never persisted.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String customerEmail;

    @Column(nullable = false)
    private String productName;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Transient
    private final List<Object> domainEvents = new ArrayList<>();

    public enum OrderStatus { PENDING, CONFIRMED, SHIPPED, CANCELLED }

    protected Order() {}

    public Order(String customerEmail, String productName, Integer quantity, BigDecimal totalAmount) {
        this.customerEmail = customerEmail;
        this.productName = productName;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    void onUpdate() { this.updatedAt = LocalDateTime.now(); }

    // ─── Domain-event helpers ─────────────────────────────────────────────────

    protected void registerEvent(Object event) { domainEvents.add(event); }

    @org.springframework.data.domain.DomainEvents
    public List<Object> domainEvents() { return Collections.unmodifiableList(domainEvents); }

    @org.springframework.data.domain.AfterDomainEventPublication
    public void clearDomainEvents() { domainEvents.clear(); }

    // ─── Business methods ─────────────────────────────────────────────────────

    public void confirm() { this.status = OrderStatus.CONFIRMED; }

    public void ship()    { this.status = OrderStatus.SHIPPED; }

    public void cancel()  { this.status = OrderStatus.CANCELLED; }

    // ─── Getters ──────────────────────────────────────────────────────────────

    public Long getId()                  { return id; }
    public String getCustomerEmail()     { return customerEmail; }
    public String getProductName()       { return productName; }
    public Integer getQuantity()         { return quantity; }
    public BigDecimal getTotalAmount()   { return totalAmount; }
    public OrderStatus getStatus()       { return status; }
    public LocalDateTime getCreatedAt()  { return createdAt; }
    public LocalDateTime getUpdatedAt()  { return updatedAt; }

    public void setStatus(OrderStatus status) { this.status = status; }
}
