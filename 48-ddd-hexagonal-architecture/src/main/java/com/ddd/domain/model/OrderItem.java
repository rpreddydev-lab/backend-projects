package com.ddd.domain.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * Entity within the Order aggregate — an order line item.
 *
 * <p>OrderItem is not an aggregate root; it only exists as part of an Order.</p>
 */
@Getter
@EqualsAndHashCode(of = {"productId", "orderId"})
@ToString
public class OrderItem {

    private Long id;       // set by persistence layer
    private Long orderId;  // back-reference set when added to order
    private final String productId;
    private final String productName;
    private final int quantity;
    private final Money unitPrice;

    /** Factory method — enforces invariants. */
    public static OrderItem of(String productId, String productName, int quantity, Money unitPrice) {
        if (productId == null || productId.isBlank()) throw new IllegalArgumentException("productId required");
        if (productName == null || productName.isBlank()) throw new IllegalArgumentException("productName required");
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        return new OrderItem(null, null, productId, productName, quantity, unitPrice);
    }

    private OrderItem(Long id, Long orderId, String productId, String productName,
                      int quantity, Money unitPrice) {
        this.id          = id;
        this.orderId     = orderId;
        this.productId   = productId;
        this.productName = productName;
        this.quantity    = quantity;
        this.unitPrice   = unitPrice;
    }

    /** Reconstruct from persistence. */
    public static OrderItem reconstitute(Long id, Long orderId, String productId,
                                         String productName, int quantity,
                                         BigDecimal unitPriceAmount, String currency) {
        return new OrderItem(id, orderId, productId, productName, quantity,
                Money.of(unitPriceAmount, currency));
    }

    public Money subtotal() {
        return unitPrice.multiply(quantity);
    }

    /** Called by Order when item is added to it. */
    void assignToOrder(Long orderId) {
        this.orderId = orderId;
    }

    void setId(Long id) {
        this.id = id;
    }
}
