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
 * Tests @CachePut behaviour:
 * 1. createProduct populates cache immediately (write-through)
 * 2. updateProduct updates cache AND evicts stale list/search caches
 * 3. @Caching composite operations
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CachePutTest {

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
    void cachePut_createProduct_immediatelyCachesResult() {
        Cache productsCache = cacheManager.getCache("products");

        // Create product — @CachePut ensures result is placed in cache
        Product created = productService.createProduct(
                "Test Monitor 4K", new BigDecimal("599.99"), 25, 1L);
        assertThat(created.getId()).isNotNull();

        // Verify it is now in the cache under its ID key
        Cache.ValueWrapper cached = productsCache.get(created.getId());
        assertThat(cached).isNotNull();
        Product cachedProduct = (Product) cached.get();
        assertThat(cachedProduct.getName()).isEqualTo("Test Monitor 4K");
    }

    @Test
    void cachePut_createProduct_doesNotRequirePriorCacheRead() {
        // With @CachePut, the cache is populated even if no one has read the product before
        Cache productsCache = cacheManager.getCache("products");

        Product created = productService.createProduct(
                "Test Webcam HD", new BigDecimal("79.99"), 50, 2L);

        // Immediately readable from cache — no DB round-trip needed
        Cache.ValueWrapper cached = productsCache.get(created.getId());
        assertThat(cached).isNotNull();
        assertThat(((Product) cached.get()).getPrice()).isEqualByComparingTo("79.99");
    }

    @Test
    void caching_updateProduct_updatesCacheAndEvictsStaleLists() {
        // Seed: get product 1 into cache and load the 'all' list
        Product original = productService.getProductById(1L);
        productService.getAllProducts(); // populates 'all' key
        productService.searchProductsByName("MacBook"); // populates search cache
        productService.getProductsByCategory("Electronics"); // populates category-products

        Cache productsCache = cacheManager.getCache("products");
        Cache searchCache  = cacheManager.getCache("product-search");
        Cache cpCache      = cacheManager.getCache("category-products");

        // Verify caches are populated
        assertThat(productsCache.get("all")).isNotNull();

        // Update product — @Caching evicts 'all', search, category-products
        // and @CachePut updates the product by ID
        Product updated = productService.updateProduct(
                1L, original.getName(), new BigDecimal("2099.99"), original.getStock());
        assertThat(updated.getPrice()).isEqualByComparingTo("2099.99");

        // 'all' should be evicted
        assertThat(productsCache.get("all")).isNull();
        // search and category-products should be evicted
        assertThat(searchCache.get("macbook")).isNull();
        assertThat(cpCache.get("electronics")).isNull();

        // But the product BY ID should be in cache with new value
        Cache.ValueWrapper byId = productsCache.get(1L);
        assertThat(byId).isNotNull();
        assertThat(((Product) byId.get()).getPrice()).isEqualByComparingTo("2099.99");
    }

    @Test
    void caching_updatePrice_updatesCacheAndEvictsPrices() {
        Cache productsCache = cacheManager.getCache("products");
        Cache pricesCache   = cacheManager.getCache("prices");

        // Seed
        productService.getProductById(2L);
        pricesCache.put(2L, new BigDecimal("1499.99")); // manually seed prices cache

        assertThat(pricesCache.get(2L)).isNotNull();

        // Update price → @CachePut updates products, @CacheEvict clears prices
        Product updated = productService.updatePrice(2L, new BigDecimal("1399.99"));
        assertThat(updated.getPrice()).isEqualByComparingTo("1399.99");

        // prices cache entry for product 2 should be gone
        assertThat(pricesCache.get(2L)).isNull();
        // products cache entry for product 2 should be updated
        Cache.ValueWrapper cached = productsCache.get(2L);
        assertThat(cached).isNotNull();
        assertThat(((Product) cached.get()).getPrice()).isEqualByComparingTo("1399.99");
    }
}
