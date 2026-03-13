package com.native2.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Product entity — demonstrates JPA entity scanning in native image.
 * Spring AOT processes all @Entity classes at build time so Hibernate
 * does not need runtime reflection to discover entity metadata.
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Positive
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @PositiveOrZero
    @Column(nullable = false)
    private int stockQuantity;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private boolean active = true;

    protected Product() {}

    public Product(String name, String description, BigDecimal price, int stockQuantity, String category) {
        this.name          = name;
        this.description   = description;
        this.price         = price;
        this.stockQuantity = stockQuantity;
        this.category      = category;
    }

    public Long       getId()            { return id; }
    public String     getName()          { return name; }
    public void       setName(String v)  { name = v; }
    public String     getDescription()   { return description; }
    public void       setDescription(String v) { description = v; }
    public BigDecimal getPrice()         { return price; }
    public void       setPrice(BigDecimal v)  { price = v; }
    public int        getStockQuantity() { return stockQuantity; }
    public void       setStockQuantity(int v) { stockQuantity = v; }
    public String     getCategory()      { return category; }
    public void       setCategory(String v)   { category = v; }
    public boolean    isActive()         { return active; }
    public void       setActive(boolean v)    { active = v; }
}
