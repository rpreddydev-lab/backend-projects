package com.redis.masterclass.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * CartItem — each user's shopping cart stored in Redis as a Hash.
 *
 * Key:   masterclass:cart:<userId>
 * Field: <productId>
 * Value: JSON-serialized CartItem
 *
 * Demonstrates:
 *  - Hash commands: HSET, HGET, HGETALL, HDEL, HINCRBY
 *  - TTL management: EXPIRE for session-scoped carts
 */
public class CartItem implements Serializable {

    private String productId;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;
    private LocalDateTime addedAt;

    public CartItem() {}

    public CartItem(String productId, String productName, int quantity, BigDecimal unitPrice) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.addedAt = LocalDateTime.now();
    }

    public BigDecimal total() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public LocalDateTime getAddedAt() { return addedAt; }
    public void setAddedAt(LocalDateTime addedAt) { this.addedAt = addedAt; }
}
