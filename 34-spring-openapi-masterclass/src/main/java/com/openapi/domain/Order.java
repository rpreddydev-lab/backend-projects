package com.openapi.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Order aggregate root.
 */
@Schema(description = "A customer order containing one or more items")
@Entity
@Table(name = "orders")
public class Order {

    @Schema(description = "Unique order identifier", example = "42", accessMode = Schema.AccessMode.READ_ONLY)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Schema(description = "System-generated order reference number", example = "ORD-2024-00042", accessMode = Schema.AccessMode.READ_ONLY)
    @Column(nullable = false, unique = true)
    private String orderNumber;

    @Schema(description = "Name of the customer placing the order", example = "Alice Smith", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Column(nullable = false)
    private String customerName;

    @Schema(description = "Customer contact email", example = "alice@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Column(nullable = false)
    private String customerEmail;

    @Schema(description = "Current status of the order")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    @Schema(description = "Total order value in USD", example = "149.97", accessMode = Schema.AccessMode.READ_ONLY)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Schema(description = "Line items belonging to this order")
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Schema(description = "When the order was placed", accessMode = Schema.AccessMode.READ_ONLY)
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Order() {}

    public Order(String orderNumber, String customerName, String customerEmail) {
        this.orderNumber   = orderNumber;
        this.customerName  = customerName;
        this.customerEmail = customerEmail;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
        recalcTotal();
    }

    private void recalcTotal() {
        totalAmount = items.stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public List<OrderItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
}
