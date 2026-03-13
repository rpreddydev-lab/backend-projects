package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * CounterService — Concept: Atomic Counters (INCR / INCRBY / DECR / GETSET)
 *
 * Redis counters are atomic because they are single-threaded.
 * INCR is a CAS-free, lock-free increment — safer and faster than DB sequences.
 *
 * Common use-cases:
 *   - Page view counters
 *   - Like/vote counts
 *   - Order sequence numbers
 *   - API usage billing metrics
 *   - Inventory stock tracking
 *
 * Key commands:
 *   INCR key           — increment by 1, returns new value (creates key=0 if missing)
 *   INCRBY key delta   — increment by delta
 *   DECR key           — decrement by 1
 *   DECRBY key delta   — decrement by delta
 *   INCRBYFLOAT key f  — float increment
 *   GETSET key value   — atomically set and return old value (deprecated, use GETDEL+SET)
 *   SET key 0          — reset counter
 *
 * Why StringRedisTemplate?
 *   Counter operations work on plain string integers.
 *   Using the JSON-serializing RedisTemplate would wrap values in quotes,
 *   making INCR fail with WRONGTYPE or wrong type error.
 */
@Service
public class CounterService {

    private static final Logger log = LoggerFactory.getLogger(CounterService.class);

    private final StringRedisTemplate stringRedisTemplate;

    @Value("${app.redis.keys.product-prefix:masterclass:product:}")
    private String productPrefix;

    public CounterService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    // ──────────────────────────────────────────
    // Basic INCR / DECR
    // ──────────────────────────────────────────

    /**
     * Atomically increment a counter by 1.
     * INCR counterKey
     * If the key doesn't exist, Redis initialises it to 0 before incrementing → returns 1.
     */
    public long increment(String counterKey) {
        Long value = stringRedisTemplate.opsForValue().increment(counterKey);
        log.debug("[COUNTER] INCR {} → {}", counterKey, value);
        return value != null ? value : 0L;
    }

    /**
     * Atomically increment by a delta.
     * INCRBY counterKey delta
     */
    public long incrementBy(String counterKey, long delta) {
        Long value = stringRedisTemplate.opsForValue().increment(counterKey, delta);
        log.debug("[COUNTER] INCRBY {} {} → {}", counterKey, delta, value);
        return value != null ? value : 0L;
    }

    /**
     * Atomically decrement by 1.
     * DECR counterKey
     */
    public long decrement(String counterKey) {
        Long value = stringRedisTemplate.opsForValue().decrement(counterKey);
        log.debug("[COUNTER] DECR {} → {}", counterKey, value);
        return value != null ? value : 0L;
    }

    /**
     * Atomically decrement by a delta.
     * DECRBY counterKey delta
     */
    public long decrementBy(String counterKey, long delta) {
        Long value = stringRedisTemplate.opsForValue().decrement(counterKey, delta);
        log.debug("[COUNTER] DECRBY {} {} → {}", counterKey, delta, value);
        return value != null ? value : 0L;
    }

    // ──────────────────────────────────────────
    // Read / Reset
    // ──────────────────────────────────────────

    /**
     * Read the current counter value.
     * GET counterKey
     */
    public Optional<Long> get(String counterKey) {
        String raw = stringRedisTemplate.opsForValue().get(counterKey);
        if (raw == null) return Optional.empty();
        return Optional.of(Long.parseLong(raw));
    }

    /**
     * Set counter to a specific value.
     * SET counterKey value
     */
    public void set(String counterKey, long value) {
        stringRedisTemplate.opsForValue().set(counterKey, String.valueOf(value));
    }

    /**
     * Set counter with a TTL (key expires after duration).
     * SET counterKey value EX seconds
     */
    public void setWithTtl(String counterKey, long value, Duration ttl) {
        stringRedisTemplate.opsForValue().set(counterKey, String.valueOf(value), ttl);
    }

    /**
     * Reset counter to zero.
     */
    public void reset(String counterKey) {
        stringRedisTemplate.opsForValue().set(counterKey, "0");
    }

    /**
     * Delete counter key entirely.
     */
    public void delete(String counterKey) {
        stringRedisTemplate.delete(counterKey);
    }

    // ──────────────────────────────────────────
    // Domain helpers
    // ──────────────────────────────────────────

    /** Track how many times a product page was viewed. */
    public long incrementProductViews(String productId) {
        return increment("masterclass:views:product:" + productId);
    }

    public long getProductViews(String productId) {
        return get("masterclass:views:product:" + productId).orElse(0L);
    }

    /** Global order sequence — monotonically increasing. */
    public long nextOrderSequence() {
        return increment("masterclass:seq:orders");
    }

    /** Daily active users per date string (e.g. "2024-06-01"). */
    public long incrementDailyActiveUsers(String date) {
        String key = "masterclass:dau:" + date;
        Long count = stringRedisTemplate.opsForValue().increment(key);
        stringRedisTemplate.expire(key, Duration.ofDays(7)); // auto-expire after 7 days
        return count != null ? count : 0L;
    }
}
