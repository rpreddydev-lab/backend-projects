package com.native2.api.dto;

import com.native2.domain.Product;

import java.math.BigDecimal;

/**
 * Read-only DTO returned from product endpoints.
 */
public class ProductResponse {

    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private int stockQuantity;
    private String category;
    private boolean active;

    public ProductResponse() {}

    /** Factory: build from entity. */
    public static ProductResponse from(Product product) {
        ProductResponse dto = new ProductResponse();
        dto.id            = product.getId();
        dto.name          = product.getName();
        dto.description   = product.getDescription();
        dto.price         = product.getPrice();
        dto.stockQuantity = product.getStockQuantity();
        dto.category      = product.getCategory();
        dto.active        = product.isActive();
        return dto;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
