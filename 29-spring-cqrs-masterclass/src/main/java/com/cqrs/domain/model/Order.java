package com.cqrs.domain.model;

import com.cqrs.cqrs.DomainEvent;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Order — the write-side aggregate root.
 *
 * This is the authoritative source of truth for order state.
 * ALL mutations go through command handlers that call methods on this class.
 *
 * Key CQRS concepts demonstrated:
 * - Aggregate root encapsulates all business rules for state transitions
 * - State changes raise DomainEvents (collected in domainEvents list)
 * - Events are published AFTER successful persistence
 * - The write model is NOT optimized for reads — projections serve queries
 *
 * JPA is used for write-model persistence (normalized relational storage).
 * The @ElementCollection maps OrderItems into a separate join table.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private String id;

    private String customerId;
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderItem> items = new ArrayList<>();

    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Domain events raised during this session — NOT persisted; published after save. */
    @Transient
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    protected Order() {}

    // ─── Factory method ───────────────────────────────────────────────────────

    public static Order create(String orderId, String customerId, String customerEmail,
                                List<OrderItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Order must have at least one item");
        }
        Order order = new Order();
        order.id            = orderId;
        order.customerId    = customerId;
        order.customerEmail = customerEmail;
        order.status        = OrderStatus.PENDING;
        order.items         = new ArrayList<>(items);
        order.totalAmount   = items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.createdAt = LocalDateTime.now();
        order.updatedAt = LocalDateTime.now();
        return order;
    }

    // ─── Business methods (state transitions) ─────────────────────────────────

    public void confirm() {
        if (status != OrderStatus.PENDING) {
            throw new IllegalStateException("Only PENDING orders can be confirmed, current: " + status);
        }
        this.status    = OrderStatus.CONFIRMED;
        this.updatedAt = LocalDateTime.now();
    }

    public void ship() {
        if (status != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Only CONFIRMED orders can be shipped, current: " + status);
        }
        this.status    = OrderStatus.SHIPPED;
        this.updatedAt = LocalDateTime.now();
    }

    public void deliver() {
        if (status != OrderStatus.SHIPPED) {
            throw new IllegalStateException("Only SHIPPED orders can be delivered, current: " + status);
        }
        this.status    = OrderStatus.DELIVERED;
        this.updatedAt = LocalDateTime.now();
    }

    public void cancel(String reason) {
        if (status == OrderStatus.SHIPPED || status == OrderStatus.DELIVERED) {
            throw new IllegalStateException("Cannot cancel order in state: " + status);
        }
        this.status    = OrderStatus.CANCELLED;
        this.updatedAt = LocalDateTime.now();
    }

    public void addItem(OrderItem item) {
        if (status != OrderStatus.PENDING) {
            throw new IllegalStateException("Items can only be added to PENDING orders");
        }
        this.items.add(item);
        recalculateTotal();
        this.updatedAt = LocalDateTime.now();
    }

    // ─── Domain event management ──────────────────────────────────────────────

    public void registerEvent(DomainEvent event) {
        this.domainEvents.add(event);
    }

    public List<DomainEvent> domainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void clearDomainEvents() {
        this.domainEvents.clear();
    }

    // ─── Getters ──────────────────────────────────────────────────────────────

    private void recalculateTotal() {
        this.totalAmount = items.stream()
                .map(OrderItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getId()             { return id; }
    public String getCustomerId()     { return customerId; }
    public String getCustomerEmail()  { return customerEmail; }
    public OrderStatus getStatus()    { return status; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
