package com.openapi.dto;

import com.openapi.domain.Product;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Product response DTO — enriched with @Schema for Swagger model documentation.
 */
@Schema(description = "Product details returned from the API")
public class ProductResponse {

    @Schema(description = "Unique product identifier", example = "1")
    private Long id;

    @Schema(description = "Product name", example = "Wireless Keyboard")
    private String name;

    @Schema(description = "Detailed description")
    private String description;

    @Schema(description = "Unique SKU code", example = "KB-WL-001")
    private String sku;

    @Schema(description = "Unit price in USD", example = "49.99")
    private BigDecimal price;

    @Schema(description = "Available stock", example = "250")
    private int stockQuantity;

    @Schema(description = "Product category", example = "Electronics")
    private String category;

    @Schema(description = "Whether the product is active", example = "true")
    private boolean active;

    @Schema(description = "Creation timestamp")
    private Instant createdAt;

    @Schema(description = "Last update timestamp")
    private Instant updatedAt;

    public ProductResponse() {}

    public static ProductResponse from(Product p) {
        ProductResponse r = new ProductResponse();
        r.id            = p.getId();
        r.name          = p.getName();
        r.description   = p.getDescription();
        r.sku           = p.getSku();
        r.price         = p.getPrice();
        r.stockQuantity = p.getStockQuantity();
        r.category      = p.getCategory();
        r.active        = p.isActive();
        r.createdAt     = p.getCreatedAt();
        r.updatedAt     = p.getUpdatedAt();
        return r;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
