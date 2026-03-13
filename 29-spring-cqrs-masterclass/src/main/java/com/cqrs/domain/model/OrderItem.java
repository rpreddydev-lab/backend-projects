package com.cqrs.domain.model;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * OrderItem — value object embedded within an Order.
 *
 * Value objects are defined by their attributes, not an identity.
 * They are embedded in the parent aggregate's table (no own ID).
 */
@Embeddable
public class OrderItem {

    private String productId;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;

    protected OrderItem() {}

    public OrderItem(String productId, String productName, int quantity, BigDecimal unitPrice) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException("Price must be non-negative");
        this.productId   = productId;
        this.productName = productName;
        this.quantity    = quantity;
        this.unitPrice   = unitPrice;
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String getProductId()   { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity()       { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
}
