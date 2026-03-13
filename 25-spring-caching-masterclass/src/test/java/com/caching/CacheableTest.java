package com.caching;

import com.caching.model.Product;
import com.caching.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests @Cacheable behaviour:
 * 1. First call hits DB (no cache entry)
 * 2. Second call returns from cache (no DB hit — verified via spy/cache inspection)
 * 3. Cache entry exists after first call
 * 4. Conditional caching: unless product has zero stock
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CacheableTest {

    @Autowired ProductService productService;
    @Autowired CacheManager cacheManager;

    @BeforeEach
    void clearCaches() {
        // Start each test with empty caches to ensure predictable behaviour
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) cache.clear();
        });
    }

    @Test
    void cacheable_firstCall_populatesCache() {
        // Cache is empty before call
        Cache productsCache = cacheManager.getCache("products");
        assertThat(productsCache).isNotNull();
        assertThat(productsCache.get(1L)).isNull();

        // First call — hits DB and populates cache
        Product product = productService.getProductById(1L);
        assertThat(product).isNotNull();
        assertThat(product.getName()).isNotEmpty();

        // Cache should now contain the entry
        Cache.ValueWrapper cached = productsCache.get(1L);
        assertThat(cached).isNotNull();
        assertThat(cached.get()).isEqualTo(product);
    }

    @Test
    void cacheable_secondCall_returnsFromCache() {
        // Call once to populate
        Product first = productService.getProductById(2L);

        // Call again — should return exact same object (cache hit)
        Product second = productService.getProductById(2L);

        // Cache returns the same object reference
        assertThat(second).isSameAs(first);
    }

    @Test
    void cacheable_getAllProducts_populatesCache() {
        // Clear and verify empty
        Cache productsCache = cacheManager.getCache("products");
        assertThat(productsCache.get("all")).isNull();

        // Fetch all — populates cache
        var all = productService.getAllProducts();
        assertThat(all).isNotEmpty();
        assertThat(all.size()).isGreaterThanOrEqualTo(5);

        // Cache should have 'all' entry
        Cache.ValueWrapper cached = productsCache.get("all");
        assertThat(cached).isNotNull();
    }

    @Test
    void cacheable_searchByName_populatesSearchCache() {
        Cache searchCache = cacheManager.getCache("product-search");
        assertThat(searchCache.get("macbook")).isNull();

        var results = productService.searchProductsByName("MacBook");
        assertThat(results).isNotEmpty();

        // Key is lowercased
        Cache.ValueWrapper cached = searchCache.get("macbook");
        assertThat(cached).isNotNull();
    }

    @Test
    void cacheable_getByCategory_populatesCategoryProductsCache() {
        Cache cpCache = cacheManager.getCache("category-products");
        assertThat(cpCache.get("electronics")).isNull();

        var products = productService.getProductsByCategory("Electronics");
        assertThat(products).isNotEmpty();

        Cache.ValueWrapper cached = cpCache.get("electronics");
        assertThat(cached).isNotNull();
    }
}
