package com.redis.masterclass.pipeline;

import com.redis.masterclass.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * PipelineService — Concept: Redis Pipeline / Batch Operations
 *
 * A pipeline sends multiple commands to Redis in a single TCP write,
 * without waiting for each individual response. Redis queues the commands
 * and returns all responses in one batch.
 *
 * Latency comparison (3 commands, 1ms RTT each):
 *   Without pipeline:  3 × RTT  = 3ms
 *   With pipeline:     1 × RTT  = 1ms (all 3 responses arrive together)
 *
 * Key difference from MULTI/EXEC:
 *   - Pipeline: client-side batching. Redis executes commands independently,
 *     other clients can interleave between them. NOT atomic.
 *   - MULTI/EXEC: server-side atomic queue. No interleaving, but adds overhead.
 *   → Use pipeline for independent bulk operations (bulk cache warm-up, stats).
 *   → Use MULTI/EXEC when atomicity is required.
 *
 * Spring API: redisTemplate.executePipelined(SessionCallback)
 *   Commands inside the callback are queued client-side and flushed on exit.
 *   Results are returned as a List<Object> in command order.
 *   NOTE: individual return values inside the callback are always NULL
 *         (the real values come back as the List<Object> result).
 */
@Service
public class PipelineService {

    private static final Logger log = LoggerFactory.getLogger(PipelineService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${app.redis.keys.product:masterclass:product:}")
    private String productKeyPrefix;

    @Value("${app.redis.ttl.product:600}")
    private long productTtl;

    public PipelineService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Bulk-write a batch of products in a single pipeline.
     * N products → 1 TCP round-trip instead of N.
     */
    public void bulkSaveProducts(List<Product> products) {
        long start = System.currentTimeMillis();

        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations ops) {
                for (Product p : products) {
                    String key = productKeyPrefix + p.getId();
                    ops.opsForValue().set(key, p, Duration.ofSeconds(productTtl));
                }
                return null;
            }
        });

        log.info("[PIPELINE] bulkSave {} products → {} results in {}ms",
                products.size(), results.size(), System.currentTimeMillis() - start);
    }

    /**
     * Bulk-read product keys in a single pipeline.
     * Returns a List<Object> — each entry is the value (or null on miss).
     */
    public List<Object> bulkGetProducts(List<String> productIds) {
        long start = System.currentTimeMillis();

        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations ops) {
                for (String id : productIds) {
                    ops.opsForValue().get(productKeyPrefix + id);
                }
                return null;
            }
        });

        log.info("[PIPELINE] bulkGet {} keys in {}ms",
                productIds.size(), System.currentTimeMillis() - start);
        return results;
    }

    /**
     * Bulk-delete keys in a single pipeline.
     */
    public void bulkDelete(List<String> keys) {
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations ops) {
                keys.forEach(ops::delete);
                return null;
            }
        });
        log.debug("[PIPELINE] bulkDelete {} keys", keys.size());
    }

    /**
     * Bulk increment counters in a single pipeline.
     * Returns the post-increment values for each key.
     */
    public List<Object> bulkIncrements(List<String> counterKeys) {
        return redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations ops) {
                counterKeys.forEach(key -> ops.opsForValue().increment(key));
                return null;
            }
        });
    }

    /**
     * Mixed pipeline: SET + EXPIRE + INCR in one round-trip.
     * Useful for cache warm-up that also updates hit counters.
     */
    public void warmCacheWithCounters(Map<String, Object> kvPairs, Duration ttl) {
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations ops) {
                kvPairs.forEach((key, value) -> {
                    ops.opsForValue().set(key, value, ttl);
                    ops.opsForValue().increment("masterclass:counters:warm");
                });
                return null;
            }
        });
    }
}
