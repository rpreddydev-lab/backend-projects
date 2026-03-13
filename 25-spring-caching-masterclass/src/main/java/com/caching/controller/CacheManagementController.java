package com.caching.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;

/**
 * CacheManagementController — exposes endpoints to inspect and manage caches.
 *
 * Demonstrates programmatic cache interaction via CacheManager.
 */
@RestController
@RequestMapping("/api/cache")
public class CacheManagementController {

    private static final Logger log = LoggerFactory.getLogger(CacheManagementController.class);

    private final CacheManager cacheManager;

    public CacheManagementController(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    /**
     * List all registered cache names.
     */
    @GetMapping
    public Collection<String> listCaches() {
        return cacheManager.getCacheNames();
    }

    /**
     * Evict a specific key from a named cache.
     */
    @DeleteMapping("/{cacheName}/{key}")
    public ResponseEntity<Map<String, String>> evictKey(@PathVariable String cacheName,
                                                         @PathVariable String key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return ResponseEntity.notFound().build();
        }
        cache.evict(key);
        log.info("Evicted key '{}' from cache '{}'", key, cacheName);
        return ResponseEntity.ok(Map.of(
                "status", "evicted",
                "cache", cacheName,
                "key", key
        ));
    }

    /**
     * Clear all entries in a named cache.
     */
    @DeleteMapping("/{cacheName}")
    public ResponseEntity<Map<String, String>> clearCache(@PathVariable String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return ResponseEntity.notFound().build();
        }
        cache.clear();
        log.info("Cleared all entries in cache '{}'", cacheName);
        return ResponseEntity.ok(Map.of(
                "status", "cleared",
                "cache", cacheName
        ));
    }

    /**
     * Clear ALL caches — use with caution.
     */
    @DeleteMapping
    public Map<String, Object> clearAllCaches() {
        Collection<String> names = cacheManager.getCacheNames();
        names.forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) cache.clear();
        });
        log.info("Cleared all caches: {}", names);
        return Map.of("status", "all caches cleared", "caches", names);
    }
}
