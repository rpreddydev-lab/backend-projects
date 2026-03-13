package com.mongodb.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Product — primary @Document demonstrating core MongoDB mapping features:
 *
 * Indexing:
 *   @Indexed(unique=true)  — unique index on sku
 *   @CompoundIndex         — compound index on category.code + price for range queries
 *   @TextIndexed           — full-text index on name + description (enables TextQuery)
 *
 * Embedding vs referencing:
 *   category (Category) — embedded (denormalised)
 *   reviews  (List<Review>) — embedded collection
 *   tags     (List<Tag>)    — @DBRef (normalised, separate "tags" collection)
 *
 * Auditing:
 *   @CreatedDate / @LastModifiedDate — auto-filled by @EnableMongoAuditing
 *
 * @Field — maps Java field name to a different MongoDB field name
 */
@Document(collection = "products")
@CompoundIndex(name = "cat_price_idx", def = "{'category.code': 1, 'price': -1}")
public class Product {

    @Id
    private String id;

    @TextIndexed(weight = 3)
    @Field("name")
    private String name;

    @TextIndexed
    @Field("description")
    private String description;

    @Indexed(unique = true)
    @Field("sku")
    private String sku;

    @Field("price")
    private BigDecimal price;

    @Field("stock")
    private int stock;

    @Field("active")
    private boolean active = true;

    /** Embedded document — stored inside product */
    @Field("category")
    private Category category;

    /** Embedded list of reviews */
    @Field("reviews")
    private List<Review> reviews = new ArrayList<>();

    /** @DBRef — stored as reference; resolved lazily by Spring Data */
    @DBRef
    @Field("tags")
    private List<Tag> tags = new ArrayList<>();

    @CreatedDate
    @Field("createdAt")
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Field("updatedAt")
    private LocalDateTime updatedAt;

    protected Product() {}

    public Product(String name, String description, String sku,
                   BigDecimal price, int stock, Category category) {
        this.name = name;
        this.description = description;
        this.sku = sku;
        this.price = price;
        this.stock = stock;
        this.category = category;
    }

    // ─── Business methods ─────────────────────────────────────────────────────

    public void addReview(Review review) { reviews.add(review); }

    public void addTag(Tag tag) { tags.add(tag); }

    public double averageRating() {
        return reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
    }

    public void adjustStock(int delta) { this.stock = Math.max(0, this.stock + delta); }

    // ─── Getters / Setters ────────────────────────────────────────────────────

    public String getId()                { return id; }
    public String getName()              { return name; }
    public String getDescription()       { return description; }
    public String getSku()               { return sku; }
    public BigDecimal getPrice()         { return price; }
    public int getStock()                { return stock; }
    public boolean isActive()            { return active; }
    public Category getCategory()        { return category; }
    public List<Review> getReviews()     { return reviews; }
    public List<Tag> getTags()           { return tags; }
    public LocalDateTime getCreatedAt()  { return createdAt; }
    public LocalDateTime getUpdatedAt()  { return updatedAt; }

    public void setName(String name)             { this.name = name; }
    public void setDescription(String desc)      { this.description = desc; }
    public void setPrice(BigDecimal price)       { this.price = price; }
    public void setStock(int stock)              { this.stock = stock; }
    public void setActive(boolean active)        { this.active = active; }
    public void setCategory(Category category)   { this.category = category; }
    public void setTags(List<Tag> tags)          { this.tags = tags; }
}
