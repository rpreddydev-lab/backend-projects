package com.redis.masterclass.repository;

import com.redis.masterclass.repository.entity.ProductRedisEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * ProductRedisRepositoryService — Concept: Spring Data Redis Repository Usage
 *
 * This service wraps {@link ProductRepository} to demonstrate how the Spring
 * Data Redis repository abstraction simplifies CRUD operations compared to
 * raw RedisTemplate usage.
 *
 * Comparison — raw RedisTemplate vs Spring Data Redis repository:
 *
 *   RedisTemplate (manual):
 *     redisTemplate.opsForHash().put("masterclass:products:" + id, "name", name);
 *     redisTemplate.opsForHash().put("masterclass:products:" + id, "price", price);
 *     redisTemplate.expire("masterclass:products:" + id, Duration.ofSeconds(600));
 *     // ... 7 more fields, index Sets, phantom key — all manual
 *
 *   Spring Data Redis repository (automatic):
 *     repository.save(entity);   ← handles all of the above
 *
 * When to use each:
 *  ┌────────────────────────────────┬─────────────────────────────────┐
 *  │  Spring Data Redis Repository  │       Raw RedisTemplate          │
 *  ├────────────────────────────────┼─────────────────────────────────┤
 *  │ Simple CRUD on domain objects  │ Custom data structures (ZSet,   │
 *  │ Finder queries via @Indexed    │   List, Bitmap, HyperLogLog)    │
 *  │ TTL + keyspace notifications   │ Pipelines / Lua scripting       │
 *  │ Less boilerplate               │ Fine-grained key control        │
 *  └────────────────────────────────┴─────────────────────────────────┘
 */
@Service
public class ProductRedisRepositoryService {

    private static final Logger log = LoggerFactory.getLogger(ProductRedisRepositoryService.class);

    private final ProductRepository repository;

    public ProductRedisRepositoryService(ProductRepository repository) {
        this.repository = repository;
    }

    // ── Save ─────────────────────────────────────────────────────────────────

    /**
     * Save a product to Redis.
     *
     * Spring Data Redis internally executes:
     *   HSET  masterclass:products:<id> id <id> name <name> …
     *   SADD  masterclass:products                         ← all-ids index
     *   SADD  masterclass:products:category:<value>        ← secondary index
     *   SADD  masterclass:products:name:<value>            ← secondary index
     *   EXPIRE masterclass:products:<id> 600              ← from @RedisHash(timeToLive=600)
     */
    public ProductRedisEntity save(ProductRedisEntity entity) {
        ProductRedisEntity saved = repository.save(entity);
        log.debug("[REPO] SAVE product id={} category={}", entity.getId(), entity.getCategory());
        return saved;
    }

    // ── Find by ID ────────────────────────────────────────────────────────────

    /**
     * Load a product by its ID.
     *
     * Executes: HGETALL masterclass:products:<id>
     * Returns Optional.empty() if the key doesn't exist or has expired.
     */
    public Optional<ProductRedisEntity> findById(String id) {
        Optional<ProductRedisEntity> result = repository.findById(id);
        log.debug("[REPO] FIND id={} found={}", id, result.isPresent());
        return result;
    }

    // ── Find by category (secondary index) ───────────────────────────────────

    /**
     * Find all products in a category using a secondary index.
     *
     * Executes:
     *   SMEMBERS masterclass:products:category:<category>  → Set of IDs
     *   HGETALL  masterclass:products:<id>                 (for each ID)
     *
     * Time complexity: O(1) + O(M * fields) where M = number of matches.
     * Much faster than SCAN ∗ for large keyspaces.
     */
    public List<ProductRedisEntity> findByCategory(String category) {
        List<ProductRedisEntity> results = repository.findByCategory(category);
        log.debug("[REPO] FIND_BY_CATEGORY category={} count={}", category, results.size());
        return results;
    }

    // ── Find by name (secondary index) ───────────────────────────────────────

    /**
     * Find products by exact name match using a secondary index.
     * @Indexed on name field maintains: masterclass:products:name:<name> → Set{id…}
     */
    public List<ProductRedisEntity> findByName(String name) {
        return repository.findByName(name);
    }

    // ── Count ─────────────────────────────────────────────────────────────────

    /**
     * Count products in a category without loading them.
     *
     * Executes: SCARD masterclass:products:category:<category>
     * O(1) — much cheaper than loading and counting.
     */
    public long countByCategory(String category) {
        return repository.countByCategory(category);
    }

    // ── Find all ─────────────────────────────────────────────────────────────

    /**
     * Load all persisted products.
     *
     * Executes:
     *   SMEMBERS masterclass:products  → all IDs
     *   HGETALL  masterclass:products:<id>  (for each)
     *
     * Avoid in large datasets — prefer pagination or findByCategory.
     */
    public Iterable<ProductRedisEntity> findAll() {
        return repository.findAll();
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    /**
     * Delete a product and clean up all its secondary index entries.
     *
     * Spring Data Redis automatically removes:
     *   DEL   masterclass:products:<id>
     *   SREM  masterclass:products                         ← all-ids index
     *   SREM  masterclass:products:category:<value>        ← secondary index
     *   SREM  masterclass:products:name:<value>            ← secondary index
     */
    public void deleteById(String id) {
        repository.deleteById(id);
        log.debug("[REPO] DELETE id={}", id);
    }

    /**
     * Check if a product exists in Redis.
     * Executes: EXISTS masterclass:products:<id>
     */
    public boolean existsById(String id) {
        return repository.existsById(id);
    }
}
