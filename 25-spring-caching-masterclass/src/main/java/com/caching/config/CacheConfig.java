package com.caching.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;

/**
 * Multi-layer Caffeine cache configuration.
 *
 * Demonstrates:
 * 1. Per-cache Caffeine specs (different TTL and max sizes per cache)
 * 2. Statistics recording for monitoring via Micrometer
 * 3. Custom KeyGenerator for composite keys
 * 4. Primary CacheManager (Caffeine L1) vs named CacheManagers
 *
 * Cache inventory:
 * ┌────────────────────┬──────────────┬───────────────────────────────────────┐
 * │ Cache Name         │ Max Size     │ TTL (expireAfterWrite)                │
 * ├────────────────────┼──────────────┼───────────────────────────────────────┤
 * │ products           │ 500          │ 5 minutes  (general product data)     │
 * │ categories         │ 100          │ 10 minutes (rarely changes)           │
 * │ prices             │ 500          │ 1 minute   (volatile — price updates) │
 * │ product-search     │ 200          │ 2 minutes  (search results)           │
 * │ category-products  │ 100          │ 5 minutes  (products by category)     │
 * └────────────────────┴──────────────┴───────────────────────────────────────┘
 */
@Configuration
@EnableCaching
public class CacheConfig {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    /**
     * Primary CacheManager — Caffeine L1 in-process cache.
     * Uses {@link SimpleCacheManager} to allow per-cache configuration.
     */
    @Bean
    @Primary
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                buildCache("products",          500, Duration.ofMinutes(5)),
                buildCache("categories",        100, Duration.ofMinutes(10)),
                buildCache("prices",            500, Duration.ofMinutes(1)),
                buildCache("product-search",    200, Duration.ofMinutes(2)),
                buildCache("category-products", 100, Duration.ofMinutes(5))
        ));
        return manager;
    }

    /**
     * Build a named Caffeine cache with size limit, TTL, and statistics enabled.
     */
    private CaffeineCache buildCache(String name, int maxSize, Duration ttl) {
        log.info("Configuring cache '{}': maxSize={}, TTL={}s", name, maxSize, ttl.getSeconds());
        return new CaffeineCache(name,
                Caffeine.newBuilder()
                        .maximumSize(maxSize)
                        .expireAfterWrite(ttl)
                        .recordStats()        // enables Micrometer metrics
                        .build()
        );
    }

    /**
     * Custom KeyGenerator: generates a composite key from class name, method name,
     * and all method parameters.
     *
     * Key format: ClassName.methodName[param1,param2,...]
     *
     * Usage:
     *   @Cacheable(cacheNames = "products", keyGenerator = "compositeKeyGenerator")
     */
    @Bean("compositeKeyGenerator")
    public KeyGenerator compositeKeyGenerator() {
        return (Object target, Method method, Object... params) -> {
            StringJoiner key = new StringJoiner(",", "[", "]");
            Arrays.stream(params).map(Object::toString).forEach(key::add);
            return target.getClass().getSimpleName() + "." + method.getName() + key;
        };
    }
}
