package com.openapi.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Product entity — also doubles as the @Schema-documented response model.
 */
@Schema(description = "A product available for purchase in the catalogue")
@Entity
@Table(name = "products")
public class Product {

    @Schema(description = "Unique product identifier", example = "1", accessMode = Schema.AccessMode.READ_ONLY)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Schema(description = "Human-readable product name", example = "Wireless Keyboard", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Column(nullable = false)
    private String name;

    @Schema(description = "Detailed product description", example = "Compact Bluetooth keyboard with backlight")
    @Column(length = 1000)
    private String description;

    @Schema(description = "SKU — unique stock-keeping unit", example = "KB-WL-001", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Column(nullable = false, unique = true)
    private String sku;

    @Schema(description = "Unit price in USD", example = "49.99", minimum = "0.01")
    @Positive
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Schema(description = "Available stock quantity", example = "250", minimum = "0")
    @PositiveOrZero
    @Column(nullable = false)
    private int stockQuantity;

    @Schema(description = "Product category", example = "Electronics", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Column(nullable = false)
    private String category;

    @Schema(description = "Whether the product is active / visible in the catalogue", example = "true")
    @Column(nullable = false)
    private boolean active = true;

    @Schema(description = "Timestamp when the product was created", accessMode = Schema.AccessMode.READ_ONLY)
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Schema(description = "Timestamp of the last update", accessMode = Schema.AccessMode.READ_ONLY)
    private Instant updatedAt;

    protected Product() {}

    public Product(String name, String description, String sku,
                   BigDecimal price, int stockQuantity, String category) {
        this.name          = name;
        this.description   = description;
        this.sku           = sku;
        this.price         = price;
        this.stockQuantity = stockQuantity;
        this.category      = category;
    }

    @PreUpdate
    void onUpdate() { this.updatedAt = Instant.now(); }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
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
    public Instant getUpdatedAt() { return updatedAt; }
}
