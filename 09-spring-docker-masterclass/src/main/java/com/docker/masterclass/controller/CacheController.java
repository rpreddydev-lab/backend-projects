package com.docker.masterclass.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * CacheController – makes Redis cache operations visible for learning.
 *
 * <p>Docker concept: This controller lets you observe that the Redis
 * cache is running inside a separate Docker container ("redis") and
 * that the app container communicates with it over the Docker bridge
 * network by Docker DNS name.
 *
 * <pre>
 *   # See all cache keys stored in the Redis container
 *   GET  /api/cache/keys
 *
 *   # Clear all caches (triggers cache misses on next request)
 *   DELETE /api/cache
 *
 *   # Manually check Redis connectivity
 *   GET  /api/cache/ping
 * </pre>
 */
@RestController
@RequestMapping("/api/cache")
public class CacheController {

    private final RedisTemplate<String, Object> redisTemplate;
    private final CacheManager cacheManager;

    public CacheController(RedisTemplate<String, Object> redisTemplate,
                           CacheManager cacheManager) {
        this.redisTemplate = redisTemplate;
        this.cacheManager = cacheManager;
    }

    /**
     * Ping the Redis container to verify Docker network connectivity.
     * In docker profile: redis host is "redis" (Docker DNS, NOT localhost).
     */
    @GetMapping("/ping")
    public ResponseEntity<Map<String, Object>> ping() {
        String pong = redisTemplate.getConnectionFactory()
                .getConnection().ping();
        return ResponseEntity.ok(Map.of(
                "status", pong,
                "redisHost", getRedisHost(),
                "note", "Host 'redis' resolved by Docker bridge network DNS"
        ));
    }

    /**
     * List all keys currently stored in the Redis container.
     * Demonstrates that cached data lives INSIDE the Docker container.
     */
    @GetMapping("/keys")
    public ResponseEntity<Map<String, Object>> listKeys() {
        Set<String> keys = redisTemplate.keys("*");
        return ResponseEntity.ok(Map.of(
                "totalKeys", keys == null ? 0 : keys.size(),
                "keys", keys == null ? Set.of() : keys,
                "cacheNames", cacheManager.getCacheNames()
        ));
    }

    /**
     * Evict all cache entries.
     * After calling this, the next GET /api/products will be a cache MISS
     * (hits the PostgreSQL container instead of the Redis container).
     */
    @DeleteMapping
    public ResponseEntity<Map<String, String>> evictAll() {
        cacheManager.getCacheNames()
                .forEach(name -> {
                    var cache = cacheManager.getCache(name);
                    if (cache != null) cache.clear();
                });
        return ResponseEntity.ok(Map.of(
                "status", "All caches cleared",
                "effect", "Next requests will be cache MISS → hit PostgreSQL container"
        ));
    }

    /**
     * Get stats about a specific cache.
     */
    @GetMapping("/{cacheName}")
    public ResponseEntity<Map<String, Object>> getCacheInfo(@PathVariable String cacheName) {
        Set<String> keys = redisTemplate.keys(cacheName + "*");
        Map<String, Object> info = new HashMap<>();
        info.put("cacheName", cacheName);
        info.put("entryCount", keys == null ? 0 : keys.size());
        info.put("keys", keys == null ? Set.of() : keys);
        return ResponseEntity.ok(info);
    }

    private String getRedisHost() {
        try {
            return redisTemplate.getConnectionFactory()
                    .getConnection().serverCommands().info("server")
                    .getProperty("redis_version", "unknown");
        } catch (Exception e) {
            return "unknown";
        }
    }
}
