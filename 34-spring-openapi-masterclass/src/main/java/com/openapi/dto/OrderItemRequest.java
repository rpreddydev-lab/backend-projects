package com.openapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * A single line-item within an order request.
 */
@Schema(description = "One product line in an order request")
public class OrderItemRequest {

    @Schema(description = "ID of the product to order", example = "5", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "Product ID is required")
    private Long productId;

    @Schema(description = "Quantity to order", example = "2", minimum = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @Positive(message = "Quantity must be positive")
    private int quantity;

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
}
