package com.cleanarch.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Product — pure domain entity.
 *
 * <p>No Spring annotations. No JPA annotations. No framework dependencies.
 * This class can be unit-tested without starting any Spring context.</p>
 */
public class Product {

    private final Long id;
    private String name;
    private BigDecimal price;
    private String category;

    /** Constructor for creating a new product (id is null until persisted). */
    public Product(String name, BigDecimal price, String category) {
        validateName(name);
        validatePrice(price);
        this.id = null;
        this.name = name;
        this.price = price;
        this.category = category;
    }

    /** Constructor for reconstituting a persisted product. */
    public Product(Long id, String name, BigDecimal price, String category) {
        validateName(name);
        validatePrice(price);
        this.id = id;
        this.name = name;
        this.price = price;
        this.category = category;
    }

    public void rename(String newName) {
        validateName(newName);
        this.name = newName;
    }

    public void updatePrice(BigDecimal newPrice) {
        validatePrice(newPrice);
        this.price = newPrice;
    }

    public void updateCategory(String category) {
        this.category = category;
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name must not be blank");
        }
    }

    private static void validatePrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Product price must be positive");
        }
    }

    // Accessors
    public Long getId() { return id; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public String getCategory() { return category; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Product p)) return false;
        return Objects.equals(id, p.id);
    }

    @Override
    public int hashCode() { return Objects.hashCode(id); }

    @Override
    public String toString() {
        return "Product{id=%d, name='%s', price=%s, category='%s'}".formatted(id, name, price, category);
    }
}
