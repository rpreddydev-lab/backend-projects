package com.redis.masterclass.scheduler;

import com.redis.masterclass.cache.ProductCacheService;
import com.redis.masterclass.model.Product;
import com.redis.masterclass.service.OnlineUsersService;
import com.redis.masterclass.metrics.RedisMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * CacheWarmupScheduler — Concept: Cache Warm-Up and Housekeeping
 *
 * Scheduled tasks that:
 *   1. Pre-load (warm) frequently-accessed products into Redis before requests arrive.
 *   2. Refresh Micrometer gauges (online user count, memory usage).
 *   3. Demonstrate @Scheduled integration with Redis.
 *
 * Spring @Scheduled requires @EnableScheduling on the main class (already present).
 *
 * Schedule expressions:
 *   fixedRate=5000       — every 5 seconds, regardless of previous run duration
 *   fixedDelay=5000      — 5 seconds after previous run completes
 *   initialDelay=10000   — wait 10s before first run
 *   cron="0 * * * * *"  — every minute at second 0
 *
 * Cache warm-up pattern (production approach):
 *   On startup / scheduled interval → load hot data from DB → put in Redis.
 *   When a request arrives, cache is already populated → zero latency miss.
 */
@Component
public class CacheWarmupScheduler {

    private static final Logger log = LoggerFactory.getLogger(CacheWarmupScheduler.class);

    private final ProductCacheService productCacheService;
    private final OnlineUsersService onlineUsersService;
    private final RedisMetricsService redisMetricsService;
    private final RedisTemplate<String, Object> redisTemplate;

    public CacheWarmupScheduler(ProductCacheService productCacheService,
                                 OnlineUsersService onlineUsersService,
                                 RedisMetricsService redisMetricsService,
                                 RedisTemplate<String, Object> redisTemplate) {
        this.productCacheService = productCacheService;
        this.onlineUsersService  = onlineUsersService;
        this.redisMetricsService = redisMetricsService;
        this.redisTemplate       = redisTemplate;
    }

    /**
     * Warm the product cache every 5 minutes.
     * Pre-loads the top-10 most popular products into Redis.
     *
     * cron = "0 *\/5 * * * *" — every 5 minutes at second 0
     * (escaped for Java string: no actual backslash before /)
     */
    @Scheduled(fixedRate = 300_000, initialDelay = 5_000)
    public void warmProductCache() {
        log.info("[SCHEDULER] Starting product cache warm-up...");
        long start = System.currentTimeMillis();

        List<Product> hotProducts = generateDemoProducts();
        int warmed = 0;

        for (Product p : hotProducts) {
            try {
                productCacheService.saveProduct(p); // @CachePut → writes to Redis
                warmed++;
            } catch (Exception e) {
                log.warn("[SCHEDULER] Failed to warm product {}: {}", p.getId(), e.getMessage());
            }
        }

        long elapsed = System.currentTimeMillis() - start;
        log.info("[SCHEDULER] Cache warm-up complete: {} products in {}ms", warmed, elapsed);
    }

    /**
     * Refresh Micrometer gauges every 30 seconds.
     * Pulls online user count from Redis Set and updates the gauge.
     */
    @Scheduled(fixedDelay = 30_000, initialDelay = 10_000)
    public void refreshMetricsGauges() {
        try {
            long onlineUsers = onlineUsersService.onlineCount();
            redisMetricsService.updateOnlineUserCount(onlineUsers);
            log.debug("[SCHEDULER] Refreshed metrics: onlineUsers={}", onlineUsers);
        } catch (Exception e) {
            log.warn("[SCHEDULER] Metrics refresh failed: {}", e.getMessage());
        }
    }

    /**
     * Log Redis cache hit ratio every 60 seconds.
     */
    @Scheduled(fixedRate = 60_000, initialDelay = 30_000)
    public void logCacheStats() {
        try {
            double hitRatio = redisMetricsService.getCacheHitRatio();
            log.info("[SCHEDULER] Cache hit ratio: {}", String.format("%.1f%%", hitRatio * 100));
        } catch (Exception e) {
            log.warn("[SCHEDULER] Cache stats logging failed: {}", e.getMessage());
        }
    }

    // ──────────────────────────────────────────
    // Demo data generator
    // ──────────────────────────────────────────

    private List<Product> generateDemoProducts() {
        return List.of(
            makeProduct("p001", "MacBook Pro M4", "Electronics", new BigDecimal("2499.99"), 50),
            makeProduct("p002", "Sony WH-1000XM5", "Electronics", new BigDecimal("349.99"), 200),
            makeProduct("p003", "Standing Desk Pro", "Furniture", new BigDecimal("599.00"), 30),
            makeProduct("p004", "Ergonomic Chair", "Furniture", new BigDecimal("799.00"), 15),
            makeProduct("p005", "4K Monitor 27\"", "Electronics", new BigDecimal("699.99"), 75),
            makeProduct("p006", "Mechanical Keyboard", "Peripherals", new BigDecimal("149.99"), 300),
            makeProduct("p007", "Wireless Mouse", "Peripherals", new BigDecimal("79.99"), 500),
            makeProduct("p008", "USB-C Hub 10-in-1", "Accessories", new BigDecimal("59.99"), 1000),
            makeProduct("p009", "Webcam 4K", "Electronics", new BigDecimal("199.99"), 120),
            makeProduct("p010", "LED Desk Lamp", "Accessories", new BigDecimal("39.99"), 800)
        );
    }

    private Product makeProduct(String id, String name, String category,
                                 BigDecimal price, int stock) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setCategory(category);
        p.setPrice(price);
        p.setStock(stock);
        p.setDescription(name + " — premium quality");
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }
}
