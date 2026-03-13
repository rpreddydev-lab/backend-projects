package com.openapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Request body for creating or updating a product.
 */
@Schema(description = "Payload for creating or updating a product")
public class ProductRequest {

    @Schema(description = "Product name", example = "Wireless Keyboard", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Name is required")
    private String name;

    @Schema(description = "Detailed description", example = "Compact Bluetooth keyboard with backlight")
    private String description;

    @Schema(description = "Unique SKU code", example = "KB-WL-001", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "SKU is required")
    private String sku;

    @Schema(description = "Unit price in USD", example = "49.99", minimum = "0.01", requiredMode = Schema.RequiredMode.REQUIRED)
    @Positive(message = "Price must be positive")
    private BigDecimal price;

    @Schema(description = "Stock quantity", example = "250", minimum = "0")
    @PositiveOrZero(message = "Stock must be zero or positive")
    private int stockQuantity;

    @Schema(description = "Product category", example = "Electronics", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Category is required")
    private String category;

    @Schema(description = "Whether product is visible in catalogue", example = "true", defaultValue = "true")
    private boolean active = true;

    // ── Getters / Setters ──────────────────────────────────────────────────

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
