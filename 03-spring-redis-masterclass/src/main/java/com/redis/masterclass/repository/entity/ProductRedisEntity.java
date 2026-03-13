package com.redis.masterclass.repository.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;
import org.springframework.data.redis.core.index.Indexed;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * ProductRedisEntity — Concept: Spring Data Redis @RedisHash
 *
 * @RedisHash maps a Java object to a Redis Hash. Spring Data Redis
 * serializes each field as a Hash field and maintains secondary indexes
 * as Redis Sets for @Indexed fields.
 *
 * Storage layout in Redis:
 *
 *   HSET  masterclass:products:<id>
 *         id          "PROD-001"
 *         name        "Laptop"
 *         category    "Electronics"
 *         price       "1299.99"
 *         stock       "42"
 *         createdAt   "2024-01-15T10:30:00"
 *
 *   SET   masterclass:products:<id>                ← phantom key for TTL tracking
 *   SADD  masterclass:products                     ← all-ids Set
 *   SADD  masterclass:products:category:Electronics  ← secondary index
 *   SADD  masterclass:products:name:Laptop           ← secondary index
 *
 * Key space notifications:
 *   When a key expires, Spring Data Redis publishes a keyspace event so
 *   application code can react (e.g. restock alerts).
 *
 * TTL:
 *   @TimeToLive annotates the field or method whose value (in seconds)
 *   sets the Hash's expiry. -1 means no expiry.
 *
 * Concept: @Indexed vs non-indexed fields
 *   Without @Indexed, findByCategory() would require a full scan (KEYS ∗) —
 *   O(N) and dangerous in production. @Indexed keeps a Set of matching IDs
 *   so lookups are O(1) SMEMBERS + O(M) HGETALL for M results.
 *   Trade-off: every write/delete must also update all index Sets.
 */
@RedisHash(value = "masterclass:products", timeToLive = 600)
public class ProductRedisEntity {

    @Id
    private String id;

    /** Indexed to support findByName() */
    @Indexed
    private String name;

    /** Indexed to support findByCategory() and countByCategory() */
    @Indexed
    private String category;

    private BigDecimal price;
    private int stock;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * @TimeToLive — per-instance TTL override.
     * If set to a positive value, EXPIRE is applied to the Hash key.
     * Unit defaults to seconds; use @TimeToLive(unit = TimeUnit.MINUTES) to change.
     *
     * Set to -1 to persist indefinitely (overrides the class-level timeToLive).
     */
    @TimeToLive(unit = TimeUnit.SECONDS)
    private Long ttl;

    public ProductRedisEntity() {}

    public ProductRedisEntity(String id, String name, String category,
                               BigDecimal price, int stock) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stock = stock;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // ── Getters & Setters ────────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Long getTtl() { return ttl; }
    public void setTtl(Long ttl) { this.ttl = ttl; }

    @Override
    public String toString() {
        return "ProductRedisEntity{id='" + id + "', name='" + name
                + "', category='" + category + "', price=" + price + "}";
    }
}
