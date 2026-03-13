package com.ddd.domain.model;

import com.ddd.domain.event.DomainEvent;
import com.ddd.domain.event.OrderCancelledEvent;
import com.ddd.domain.event.OrderConfirmedEvent;
import com.ddd.domain.event.OrderPlacedEvent;
import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Aggregate Root: Order.
 *
 * <p>In DDD, the aggregate root is the only entry point for mutations within
 * the aggregate boundary. All business invariants are enforced here.
 * The Order aggregate contains OrderItems.</p>
 *
 * <p>In Hexagonal Architecture, this class has ZERO infrastructure dependencies —
 * no JPA annotations, no Spring annotations. It is pure Java.</p>
 */
@Getter
public class Order {

    private Long id;        // null until persisted
    private final CustomerId customerId;
    private OrderStatus status;
    private final List<OrderItem> items;
    private Money totalAmount;
    private final Instant createdAt;
    private Instant updatedAt;

    // Domain events raised during this aggregate lifecycle — cleared after publishing
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    // -------------------------------------------------------------------
    // Factory method — only way to create a new Order
    // -------------------------------------------------------------------
    public static Order create(CustomerId customerId) {
        Order order = new Order(null, customerId, OrderStatus.PENDING, new ArrayList<>(),
                Money.ZERO_USD, Instant.now(), Instant.now());
        order.domainEvents.add(new OrderPlacedEvent(customerId.value(), Instant.now()));
        return order;
    }

    /** Reconstitute from persistence — no events raised. */
    public static Order reconstitute(Long id, CustomerId customerId, OrderStatus status,
                                     List<OrderItem> items, Money totalAmount,
                                     Instant createdAt, Instant updatedAt) {
        return new Order(id, customerId, status, new ArrayList<>(items),
                totalAmount, createdAt, updatedAt);
    }

    private Order(Long id, CustomerId customerId, OrderStatus status, List<OrderItem> items,
                  Money totalAmount, Instant createdAt, Instant updatedAt) {
        this.id          = id;
        this.customerId  = customerId;
        this.status      = status;
        this.items       = items;
        this.totalAmount = totalAmount;
        this.createdAt   = createdAt;
        this.updatedAt   = updatedAt;
    }

    // -------------------------------------------------------------------
    // Business behaviour — enforces invariants
    // -------------------------------------------------------------------

    /** Add a line item. Only allowed in PENDING state. */
    public void addItem(OrderItem item) {
        assertStatus(OrderStatus.PENDING, "add items to");
        item.assignToOrder(this.id);
        items.add(item);
        recalculateTotal();
        updatedAt = Instant.now();
    }

    /** Confirm the order — transitions PENDING → CONFIRMED. */
    public void confirm() {
        assertCanTransition(OrderStatus.CONFIRMED);
        if (items.isEmpty()) throw new IllegalStateException("Cannot confirm an empty order");
        status    = OrderStatus.CONFIRMED;
        updatedAt = Instant.now();
        domainEvents.add(new OrderConfirmedEvent(id, customerId.value(), totalAmount, Instant.now()));
    }

    /** Cancel the order — transitions PENDING/CONFIRMED → CANCELLED. */
    public void cancel(String reason) {
        assertCanTransition(OrderStatus.CANCELLED);
        status    = OrderStatus.CANCELLED;
        updatedAt = Instant.now();
        domainEvents.add(new OrderCancelledEvent(id, customerId.value(), reason, Instant.now()));
    }

    /** Ship the confirmed order. */
    public void ship() {
        assertCanTransition(OrderStatus.SHIPPED);
        status    = OrderStatus.SHIPPED;
        updatedAt = Instant.now();
    }

    /** Mark as delivered. */
    public void deliver() {
        assertCanTransition(OrderStatus.DELIVERED);
        status    = OrderStatus.DELIVERED;
        updatedAt = Instant.now();
    }

    // -------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------

    private void assertStatus(OrderStatus required, String action) {
        if (status != required) {
            throw new IllegalStateException(
                "Cannot " + action + " order in status " + status + ". Required: " + required);
        }
    }

    private void assertCanTransition(OrderStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException(
                "Invalid transition: " + status + " → " + next);
        }
    }

    private void recalculateTotal() {
        totalAmount = items.stream()
                          .map(OrderItem::subtotal)
                          .reduce(Money.ZERO_USD, Money::add);
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<DomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    public void clearDomainEvents() {
        domainEvents.clear();
    }

    /** Called by persistence layer after insert. */
    public void setId(Long id) {
        this.id = id;
        items.forEach(i -> i.assignToOrder(id));
    }
}
