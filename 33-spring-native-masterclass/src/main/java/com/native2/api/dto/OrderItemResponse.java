package com.native2.api.dto;

import com.native2.domain.OrderItem;

import java.math.BigDecimal;

/**
 * Read-only DTO for a single order line-item.
 */
public class OrderItemResponse {

    private Long id;
    private Long productId;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;

    public OrderItemResponse() {}

    public static OrderItemResponse from(OrderItem item) {
        OrderItemResponse dto = new OrderItemResponse();
        dto.id          = item.getId();
        dto.productId   = item.getProduct() != null ? item.getProduct().getId() : null;
        dto.productName = item.getProduct() != null ? item.getProduct().getName() : null;
        dto.quantity    = item.getQuantity();
        dto.unitPrice   = item.getUnitPrice();
        dto.lineTotal   = item.getLineTotal();
        return dto;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
}
