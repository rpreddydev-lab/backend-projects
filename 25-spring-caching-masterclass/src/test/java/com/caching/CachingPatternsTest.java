package com.caching;

import com.caching.service.CategoryService;
import com.caching.service.PriceService;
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
 * Tests miscellaneous caching patterns:
 * 1. Category @CacheConfig class-level configuration
 * 2. PriceService short-TTL volatile cache
 * 3. Composite key generation for customer-specific prices
 * 4. Cache warm-up
 * 5. CacheConfig: correct cache names registered
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CachingPatternsTest {

    @Autowired CategoryService categoryService;
    @Autowired ProductService  productService;
    @Autowired PriceService    priceService;
    @Autowired CacheManager    cacheManager;

    @BeforeEach
    void clearCaches() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) cache.clear();
        });
    }

    // ─── CacheConfig / CacheManager ───────────────────────────────────────────

    @Test
    void cacheConfig_allExpectedCachesRegistered() {
        var names = cacheManager.getCacheNames();
        assertThat(names).contains("products", "categories", "prices",
                "product-search", "category-products");
    }

    // ─── @CacheConfig class-level (CategoryService) ───────────────────────────

    @Test
    void categoryService_getCategoryById_cachesResult() {
        Cache categoriesCache = cacheManager.getCache("categories");
        assertThat(categoriesCache.get(1L)).isNull();

        var cat = categoryService.getCategoryById(1L);
        assertThat(cat).isNotNull();
        assertThat(categoriesCache.get(1L)).isNotNull();
    }

    @Test
    void categoryService_getAllCategories_cachesUnderAllKey() {
        Cache categoriesCache = cacheManager.getCache("categories");
        assertThat(categoriesCache.get("all")).isNull();

        var all = categoryService.getAllCategories();
        assertThat(all).hasSizeGreaterThanOrEqualTo(5);

        assertThat(categoriesCache.get("all")).isNotNull();
    }

    @Test
    void categoryService_createCategory_evictsAllKey() {
        // Populate 'all' key
        categoryService.getAllCategories();
        Cache categoriesCache = cacheManager.getCache("categories");
        assertThat(categoriesCache.get("all")).isNotNull();

        // Create new category → 'all' evicted
        categoryService.createCategory("TestCat-" + System.currentTimeMillis(), "Test");
        assertThat(categoriesCache.get("all")).isNull();
    }

    @Test
    void categoryService_updateCategory_evictsAllEntries() {
        // Populate cache
        categoryService.getCategoryById(1L);
        categoryService.getAllCategories();
        Cache categoriesCache = cacheManager.getCache("categories");
        assertThat(categoriesCache.get(1L)).isNotNull();
        assertThat(categoriesCache.get("all")).isNotNull();

        // Update — allEntries=true evicts everything
        categoryService.updateCategory(1L, "Electronics", "Updated description");
        assertThat(categoriesCache.get(1L)).isNull();
        assertThat(categoriesCache.get("all")).isNull();
    }

    // ─── PriceService volatile cache ──────────────────────────────────────────

    @Test
    void priceService_getLivePrice_cachesResult() {
        Cache pricesCache = cacheManager.getCache("prices");
        assertThat(pricesCache.get(1L)).isNull();

        BigDecimal price1 = priceService.getLivePrice(1L);
        assertThat(price1).isPositive();

        // Second call — should return cached value (same BigDecimal)
        BigDecimal price2 = priceService.getLivePrice(1L);
        assertThat(price2).isEqualByComparingTo(price1);

        // Cache has the entry
        assertThat(pricesCache.get(1L)).isNotNull();
    }

    @Test
    void priceService_getDiscountedPrice_usesCompositeKey() {
        Cache pricesCache = cacheManager.getCache("prices");

        BigDecimal price = priceService.getDiscountedPrice(2L, "customer-A");
        assertThat(price).isPositive();

        // Key is "2-customer-A" (SpEL: #productId + '-' + #customerId)
        assertThat(pricesCache.get("2-customer-A")).isNotNull();
    }

    @Test
    void priceService_evictPrice_removesFromCache() {
        priceService.getLivePrice(3L);
        Cache pricesCache = cacheManager.getCache("prices");
        assertThat(pricesCache.get(3L)).isNotNull();

        priceService.evictPrice(3L);
        assertThat(pricesCache.get(3L)).isNull();
    }

    @Test
    void priceService_evictAllPrices_clearsEntireCache() {
        priceService.getLivePrice(1L);
        priceService.getLivePrice(2L);
        priceService.getLivePrice(3L);

        Cache pricesCache = cacheManager.getCache("prices");
        assertThat(pricesCache.get(1L)).isNotNull();

        priceService.evictAllPrices();

        assertThat(pricesCache.get(1L)).isNull();
        assertThat(pricesCache.get(2L)).isNull();
        assertThat(pricesCache.get(3L)).isNull();
    }

    // ─── Cache warm-up ────────────────────────────────────────────────────────

    @Test
    void productService_warmupCache_populatesAllProductEntries() {
        Cache productsCache = cacheManager.getCache("products");
        // Start empty
        assertThat(productsCache.get(1L)).isNull();

        // Warm up
        productService.warmupCache();

        // All products should now be individually cached
        assertThat(productsCache.get(1L)).isNotNull();
        assertThat(productsCache.get(2L)).isNotNull();
        assertThat(productsCache.get(3L)).isNotNull();
    }
}
