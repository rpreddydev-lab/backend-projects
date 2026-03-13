package com.openapi.dto;

import com.openapi.domain.OrderItem;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Order line-item response DTO.
 */
@Schema(description = "A single line item within an order response")
public class OrderItemResponse {

    @Schema(description = "Line-item ID", example = "101")
    private Long id;

    @Schema(description = "Product ID", example = "5")
    private Long productId;

    @Schema(description = "Product name at time of order", example = "Wireless Keyboard")
    private String productName;

    @Schema(description = "Product SKU at time of order", example = "KB-WL-001")
    private String productSku;

    @Schema(description = "Quantity ordered", example = "2")
    private int quantity;

    @Schema(description = "Unit price at time of order", example = "49.99")
    private BigDecimal unitPrice;

    @Schema(description = "Line total (unitPrice × quantity)", example = "99.98")
    private BigDecimal lineTotal;

    public OrderItemResponse() {}

    public static OrderItemResponse from(OrderItem item) {
        OrderItemResponse r = new OrderItemResponse();
        r.id          = item.getId();
        r.productId   = item.getProduct() != null ? item.getProduct().getId() : null;
        r.productName = item.getProduct() != null ? item.getProduct().getName() : null;
        r.productSku  = item.getProduct() != null ? item.getProduct().getSku() : null;
        r.quantity    = item.getQuantity();
        r.unitPrice   = item.getUnitPrice();
        r.lineTotal   = item.getLineTotal();
        return r;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductSku() { return productSku; }
    public void setProductSku(String productSku) { this.productSku = productSku; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
}
