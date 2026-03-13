package com.redis.masterclass.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

/**
 * RedisMetricsService — Concept: Observability with Micrometer
 *
 * Exposes Redis operational metrics via Micrometer counters, timers, and gauges.
 * Prometheus scrapes these at /actuator/prometheus → Grafana dashboard.
 *
 * Metric types:
 *   Counter — monotonically increasing (cache hits, cache misses, publish events)
 *   Gauge   — current snapshot value (connected clients, online users)
 *   Timer   — latency histogram + percentiles (command execution time)
 *   Summary — percentile-based distribution summaries
 *
 * Production Redis metrics to monitor:
 *   redis_cache_hit_ratio           — should be high (>95%)
 *   redis_command_duration_seconds  — latency per command type
 *   redis_connected_clients         — from INFO clients
 *   redis_memory_used_bytes         — from INFO memory
 *   redis_expired_keys_total        — from INFO stats
 *   redis_evicted_keys_total        — from INFO stats
 *   redis_keyspace_hits_total       — from INFO stats
 *   redis_keyspace_misses_total     — from INFO stats
 */
@Service
public class RedisMetricsService {

    private static final Logger log = LoggerFactory.getLogger(RedisMetricsService.class);

    // Micrometer metrics
    private final Counter cacheHitCounter;
    private final Counter cacheMissCounter;
    private final Counter pubSubPublishCounter;
    private final Counter rateLimitAllowedCounter;
    private final Counter rateLimitDeniedCounter;
    private final Counter lockAcquiredCounter;
    private final Counter lockFailedCounter;
    private final Timer   cacheGetTimer;
    private final Timer   cachePutTimer;

    // Gauge backing values (AtomicLong for thread-safety)
    private final AtomicLong onlineUserCount = new AtomicLong(0);

    private final RedisTemplate<String, Object> redisTemplate;

    public RedisMetricsService(MeterRegistry meterRegistry,
                                RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;

        // Cache hit/miss counters
        this.cacheHitCounter = Counter.builder("redis.cache.hits")
                .description("Number of Redis cache hits")
                .tag("app", "redis-masterclass")
                .register(meterRegistry);

        this.cacheMissCounter = Counter.builder("redis.cache.misses")
                .description("Number of Redis cache misses")
                .tag("app", "redis-masterclass")
                .register(meterRegistry);

        // Pub/Sub publish counter
        this.pubSubPublishCounter = Counter.builder("redis.pubsub.published")
                .description("Events published via Redis Pub/Sub")
                .tag("channel", "masterclass:events")
                .register(meterRegistry);

        // Rate limiter counters
        this.rateLimitAllowedCounter = Counter.builder("redis.ratelimit.allowed")
                .description("Requests allowed by rate limiter")
                .register(meterRegistry);

        this.rateLimitDeniedCounter = Counter.builder("redis.ratelimit.denied")
                .description("Requests denied by rate limiter")
                .register(meterRegistry);

        // Distributed lock counters
        this.lockAcquiredCounter = Counter.builder("redis.lock.acquired")
                .description("Distributed locks successfully acquired")
                .register(meterRegistry);

        this.lockFailedCounter = Counter.builder("redis.lock.failed")
                .description("Distributed lock acquisition failures")
                .register(meterRegistry);

        // Timers for cache latency
        this.cacheGetTimer = Timer.builder("redis.cache.get.duration")
                .description("Time to execute a cache GET")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        this.cachePutTimer = Timer.builder("redis.cache.put.duration")
                .description("Time to execute a cache PUT")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        // Gauge — reports current online user count
        Gauge.builder("redis.online.users", onlineUserCount, AtomicLong::get)
                .description("Current number of online users tracked in Redis Set")
                .register(meterRegistry);

        // Gauge — pulls live connected_clients from Redis INFO every scrape
        Gauge.builder("redis.connected.clients", this, RedisMetricsService::getConnectedClients)
                .description("Number of clients currently connected to Redis")
                .register(meterRegistry);

        Gauge.builder("redis.memory.used.bytes", this, RedisMetricsService::getMemoryUsedBytes)
                .description("Amount of memory used by Redis in bytes")
                .register(meterRegistry);
    }

    // ──────────────────────────────────────────
    // Recording methods
    // ──────────────────────────────────────────

    public void recordCacheHit()  { cacheHitCounter.increment(); }
    public void recordCacheMiss() { cacheMissCounter.increment(); }
    public void recordPublish()   { pubSubPublishCounter.increment(); }
    public void recordRateLimitAllowed() { rateLimitAllowedCounter.increment(); }
    public void recordRateLimitDenied()  { rateLimitDeniedCounter.increment(); }
    public void recordLockAcquired()     { lockAcquiredCounter.increment(); }
    public void recordLockFailed()       { lockFailedCounter.increment(); }

    public Timer getCacheGetTimer()  { return cacheGetTimer; }
    public Timer getCachePutTimer()  { return cachePutTimer; }

    public void updateOnlineUserCount(long count) {
        onlineUserCount.set(count);
    }

    // ──────────────────────────────────────────
    // Redis INFO scraping for Gauges
    // ──────────────────────────────────────────

    public double getConnectedClients() {
        try {
            Properties info = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .serverCommands()
                    .info("clients");
            if (info == null) return 0;
            String val = info.getProperty("connected_clients");
            return val != null ? Double.parseDouble(val.trim()) : 0;
        } catch (Exception e) {
            log.warn("[METRICS] Could not read connected_clients: {}", e.getMessage());
            return 0;
        }
    }

    public double getMemoryUsedBytes() {
        try {
            Properties info = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .serverCommands()
                    .info("memory");
            if (info == null) return 0;
            String val = info.getProperty("used_memory");
            return val != null ? Double.parseDouble(val.trim()) : 0;
        } catch (Exception e) {
            log.warn("[METRICS] Could not read used_memory: {}", e.getMessage());
            return 0;
        }
    }

    // ──────────────────────────────────────────
    // Cache hit ratio helper
    // ──────────────────────────────────────────

    /** Returns cache hit ratio 0.0–1.0 based on counters since app start. */
    public double getCacheHitRatio() {
        double hits   = cacheHitCounter.count();
        double misses = cacheMissCounter.count();
        double total  = hits + misses;
        return total == 0 ? 0.0 : hits / total;
    }
}
