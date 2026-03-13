package com.caching;

import com.caching.model.Product;
import com.caching.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests @CacheEvict behaviour:
 * 1. deleteProduct evicts all related caches
 * 2. updateProduct evicts stale list caches
 * 3. Manual cache eviction via CacheManager
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CacheEvictTest {

    @Autowired ProductService productService;
    @Autowired CacheManager cacheManager;

    @BeforeEach
    void clearCaches() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) cache.clear();
        });
    }

    @Test
    void cacheEvict_deleteProduct_evictsAllRelatedEntries() {
        // Create a product to delete
        Product toDelete = productService.createProduct(
                "Temp Gadget", new BigDecimal("19.99"), 10, 2L);
        Long id = toDelete.getId();

        // Populate all relevant caches
        productService.getProductById(id);          // products cache by ID
        productService.getAllProducts();             // products 'all'
        productService.getProductsByCategory("Peripherals"); // category-products

        Cache productsCache = cacheManager.getCache("products");
        Cache cpCache       = cacheManager.getCache("category-products");

        assertThat(productsCache.get(id)).isNotNull();
        assertThat(productsCache.get("all")).isNotNull();
        assertThat(cpCache.get("peripherals")).isNotNull();

        // Delete — all caches should be evicted
        productService.deleteProduct(id);

        assertThat(productsCache.get(id)).isNull();
        assertThat(productsCache.get("all")).isNull();
        assertThat(cpCache.get("peripherals")).isNull();
    }

    @Test
    void cacheEvict_update_evictsAllListCaches() {
        // Populate list caches
        productService.getAllProducts();
        productService.getProductsByCategory("Electronics");

        Cache productsCache = cacheManager.getCache("products");
        Cache cpCache       = cacheManager.getCache("category-products");

        assertThat(productsCache.get("all")).isNotNull();
        assertThat(cpCache.get("electronics")).isNotNull();

        // Update any product → list caches evicted
        Product p = productService.getProductById(3L);
        productService.updateProduct(3L, p.getName(), p.getPrice().add(BigDecimal.ONE), p.getStock());

        assertThat(productsCache.get("all")).isNull();
        assertThat(cpCache.get("electronics")).isNull();
    }

    @Test
    void cacheEvict_manualEviction_viaCacheManager() {
        // Manually populate a cache entry
        Cache productsCache = cacheManager.getCache("products");
        productsCache.put("test-key", "test-value");
        assertThat(productsCache.get("test-key")).isNotNull();

        // Manually evict
        productsCache.evict("test-key");
        assertThat(productsCache.get("test-key")).isNull();
    }

    @Test
    void cacheEvict_clearAll_viaController() {
        // Populate multiple caches
        productService.getProductById(1L);
        productService.getAllProducts();
        productService.getProductsByCategory("Electronics");

        Cache productsCache = cacheManager.getCache("products");
        Cache cpCache       = cacheManager.getCache("category-products");
        assertThat(productsCache.get(1L)).isNotNull();
        assertThat(cpCache.get("electronics")).isNotNull();

        // Clear via CacheManager directly (simulating what CacheManagementController does)
        cacheManager.getCacheNames().forEach(name -> {
            Cache c = cacheManager.getCache(name);
            if (c != null) c.clear();
        });

        assertThat(productsCache.get(1L)).isNull();
        assertThat(cpCache.get("electronics")).isNull();
    }
}
