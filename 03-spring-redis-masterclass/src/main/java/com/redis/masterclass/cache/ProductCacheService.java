package com.redis.masterclass.cache;

import com.redis.masterclass.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ProductCacheService — Concept: Spring @Cacheable + Cache-Aside Pattern
 *
 * Demonstrates all three cache annotation patterns:
 *
 *  @Cacheable   — READ: check cache first, load from source on miss, cache result.
 *                 If the cache already has a value for the key, the method body is
 *                 NOT executed (Spring short-circuits it).
 *
 *  @CachePut    — WRITE-THROUGH: method ALWAYS executes, result stored in cache.
 *                 Use for: create / update operations where you want the cache
 *                 to be immediately consistent.
 *
 *  @CacheEvict  — INVALIDATION: removes cache entry. Use after deletes.
 *                 allEntries=true clears the whole named cache.
 *
 *  @Caching     — Compose multiple cache ops in one annotation.
 *
 * Cache-Aside vs Write-Through trade-off:
 *   Cache-Aside: simpler, lazy. Cache might be stale momentarily after a write.
 *   Write-Through: cache always up-to-date, but every write pays the cache cost.
 *   → For product catalog (low write rate), @CachePut on update is fine.
 *
 * The in-memory "database" (ConcurrentHashMap) simulates a real JPA repository
 * so we can demonstrate caching without requiring a persistent DB connection.
 */
@Service
public class ProductCacheService {

    private static final Logger log = LoggerFactory.getLogger(ProductCacheService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${app.redis.keys.product:masterclass:product:}")
    private String productKeyPrefix;

    @Value("${app.redis.ttl.product:600}")
    private long productTtl;

    // Simulated DB — in a real app this would be a JPA repository
    private final ConcurrentHashMap<String, Product> database = new ConcurrentHashMap<>();

    public ProductCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    // ── @Cacheable — Cache-Aside Read ────────────────────────────────────────

    /**
     * GET product by ID using @Cacheable (Spring AOP cache abstraction).
     *
     * Flow:
     *   1. Spring checks cache "products" for key productId
     *   2. Cache HIT  → return cached value immediately (method body skipped)
     *   3. Cache MISS → execute method body → Spring stores result in cache
     *
     * Redis key: masterclass:products::PROD-001
     */
    @Cacheable(cacheNames = "products", key = "#productId",
               unless = "#result == null")
    public Product getProductById(String productId) {
        log.debug("[CACHE MISS] Loading product {} from database", productId);
        return database.get(productId);
    }

    // ── @CachePut — Write-Through ─────────────────────────────────────────────

    /**
     * SAVE product — write to "database" AND update the cache atomically.
     * @CachePut always executes the method and stores the return value in cache.
     */
    @CachePut(cacheNames = "products", key = "#product.id")
    @CacheEvict(cacheNames = "product-list", allEntries = true)
    public Product saveProduct(Product product) {
        log.debug("[WRITE-THROUGH] Saving product {} to database + cache", product.getId());
        database.put(product.getId(), product);
        return product;
    }

    // ── @CacheEvict — Invalidation ────────────────────────────────────────────

    /**
     * DELETE product — remove from "database" and evict from cache.
     * Also evicts the product-list cache since the list has changed.
     */
    @Caching(evict = {
        @CacheEvict(cacheNames = "products",     key = "#productId"),
        @CacheEvict(cacheNames = "product-list", allEntries = true)
    })
    public void deleteProduct(String productId) {
        log.debug("[CACHE EVICT] Deleting product {}", productId);
        database.remove(productId);
    }

    // ── @Cacheable on collection ──────────────────────────────────────────────

    /**
     * LIST all products — cached for 2 minutes (see CacheConfig).
     * The entire result list is serialized as one cache entry.
     */
    @Cacheable(cacheNames = "product-list", key = "'all'")
    public List<Product> getAllProducts() {
        log.debug("[CACHE MISS] Loading all products from database");
        return List.copyOf(database.values());
    }

    // ── Manual Cache-Aside (raw RedisTemplate) ────────────────────────────────

    /**
     * Manual cache-aside using RedisTemplate directly.
     * Useful when you need fine-grained control: custom TTL, conditional caching,
     * or operations not easily expressed via @Cacheable.
     *
     * Pattern:
     *   1. Try GET from Redis
     *   2. On miss: load from source
     *   3. SET in Redis with EXPIRE
     *   4. Return value
     */
    public Product getProductManual(String productId) {
        String key = productKeyPrefix + productId;

        // 1. Check cache
        Object cached = redisTemplate.opsForValue().get(key);
        if (cached instanceof Product product) {
            log.debug("[MANUAL CACHE HIT] product={}", productId);
            return product;
        }

        // 2. Load from "DB"
        Product product = database.get(productId);
        if (product == null) return null;

        // 3. Store in Redis with TTL
        redisTemplate.opsForValue().set(key, product, Duration.ofSeconds(productTtl));
        log.debug("[MANUAL CACHE SET] product={} ttl={}s", productId, productTtl);
        return product;
    }

    /**
     * Invalidate the manual cache key (used by update/delete).
     */
    public void evictManual(String productId) {
        redisTemplate.delete(productKeyPrefix + productId);
    }

    // ── Seed helper ───────────────────────────────────────────────────────────

    public void seedDatabase(Product product) {
        database.put(product.getId(), product);
    }

    public int getDatabaseSize() {
        return database.size();
    }
}
