package com.native2.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Order entity — demonstrates relationships in native image JPA.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String customerName;

    @Column(nullable = false)
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {}

    public Order(String customerName, String customerEmail) {
        this.customerName  = customerName;
        this.customerEmail = customerEmail;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
        recalculateTotal();
    }

    public void recalculateTotal() {
        totalAmount = items.stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long        getId()            { return id; }
    public String      getCustomerName()  { return customerName; }
    public void        setCustomerName(String v)  { customerName = v; }
    public String      getCustomerEmail() { return customerEmail; }
    public void        setCustomerEmail(String v) { customerEmail = v; }
    public OrderStatus getStatus()        { return status; }
    public void        setStatus(OrderStatus v) { status = v; }
    public BigDecimal  getTotalAmount()   { return totalAmount; }
    public Instant     getCreatedAt()     { return createdAt; }
    public List<OrderItem> getItems()     { return items; }
}
