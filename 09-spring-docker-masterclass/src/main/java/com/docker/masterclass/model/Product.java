package com.docker.masterclass.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Product entity persisted in PostgreSQL.
 * Demonstrates Docker volume persistence – data survives container restarts
 * when backed by a named Docker volume (see docker-compose.yml).
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Product name is required")
    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Positive(message = "Price must be positive")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stock = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    // ── Constructors ─────────────────────────────────────────
    public Product() {}

    // ── Builder ───────────────────────────────────────────────
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Long id;
        private String name;
        private String description;
        private BigDecimal price;
        private Integer stock = 0;
        private Boolean active = true;

        public Builder id(Long id)            { this.id = id; return this; }
        public Builder name(String name)      { this.name = name; return this; }
        public Builder description(String d)  { this.description = d; return this; }
        public Builder price(BigDecimal p)    { this.price = p; return this; }
        public Builder stock(Integer s)       { this.stock = s; return this; }
        public Builder active(Boolean a)      { this.active = a; return this; }

        public Product build() {
            Product p = new Product();
            p.id = id; p.name = name; p.description = description;
            p.price = price; p.stock = stock; p.active = active;
            return p;
        }
    }

    // ── Getters & Setters ─────────────────────────────────────
    public Long getId()                            { return id; }
    public void setId(Long id)                     { this.id = id; }
    public String getName()                        { return name; }
    public void setName(String name)               { this.name = name; }
    public String getDescription()                 { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice()                   { return price; }
    public void setPrice(BigDecimal price)         { this.price = price; }
    public Integer getStock()                      { return stock; }
    public void setStock(Integer stock)            { this.stock = stock; }
    public Boolean getActive()                     { return active; }
    public void setActive(Boolean active)          { this.active = active; }
    public LocalDateTime getCreatedAt()            { return createdAt; }
    public LocalDateTime getUpdatedAt()            { return updatedAt; }

    @Override
    public String toString() {
        return "Product{id=" + id + ", name='" + name + "', price=" + price + "}";
    }
}
