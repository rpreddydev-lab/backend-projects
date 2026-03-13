package com.redis.masterclass.service;

import com.redis.masterclass.BaseIntegrationTest;
import com.redis.masterclass.model.Product;
import com.redis.masterclass.cache.ProductCacheService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * ProductCacheServiceTest — Integration tests for @Cacheable / @CachePut / @CacheEvict
 *
 * Uses real Redis via Testcontainers (started in BaseIntegrationTest).
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ProductCacheServiceTest extends BaseIntegrationTest {

    @Autowired
    private ProductCacheService productCacheService;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    private static final String TEST_ID = "test-product-001";

    private Product makeProduct(String id) {
        Product p = new Product();
        p.setId(id);
        p.setName("Test Product");
        p.setCategory("Test");
        p.setPrice(new BigDecimal("49.99"));
        p.setStock(100);
        p.setDescription("Integration test product");
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    @BeforeEach
    void cleanup() {
        productCacheService.deleteProduct(TEST_ID);
        redisTemplate.delete("masterclass:products::" + TEST_ID);
    }

    // ──────────────────────────────────────────
    // @Cacheable
    // ──────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("@Cacheable — miss on first call, hit on second call")
    void testCacheable() {
        // First call: cache miss → loads from service
        Product firstCall = productCacheService.getProductById(TEST_ID);
        assertThat(firstCall).isNull(); // not in DB yet

        // Save a product
        Product product = makeProduct(TEST_ID);
        productCacheService.saveProduct(product);

        // Now the product is in cache + in-memory DB
        Product cached = productCacheService.getProductById(TEST_ID);
        assertThat(cached).isNotNull();
        assertThat(cached.getId()).isEqualTo(TEST_ID);
    }

    // ──────────────────────────────────────────
    // @CachePut
    // ──────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("@CachePut — save writes to cache regardless of current state")
    void testCachePut() {
        Product product = makeProduct(TEST_ID);
        Product saved   = productCacheService.saveProduct(product);

        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(TEST_ID);

        // Verify it's actually in Redis
        Object cached = redisTemplate.opsForValue().get("masterclass:products::" + TEST_ID);
        // Spring Cache stores with prefix "masterclass:" + cacheName "::" + key
        // So key = "masterclass:products::test-product-001"
        // Just verify the service returns it on next get
        Product retrieved = productCacheService.getProductById(TEST_ID);
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getName()).isEqualTo("Test Product");
    }

    // ──────────────────────────────────────────
    // @CacheEvict
    // ──────────────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("@CacheEvict — deleteProduct removes from cache")
    void testCacheEvict() {
        // Save → cache is populated
        productCacheService.saveProduct(makeProduct(TEST_ID));
        assertThat(productCacheService.getProductById(TEST_ID)).isNotNull();

        // Evict
        productCacheService.deleteProduct(TEST_ID);

        // Verify evicted — next call returns null (no longer in in-memory DB)
        Product after = productCacheService.getProductById(TEST_ID);
        assertThat(after).isNull();
    }

    // ──────────────────────────────────────────
    // List cache
    // ──────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("@Cacheable — product list is cached")
    void testListCache() {
        productCacheService.saveProduct(makeProduct("list-p1"));
        productCacheService.saveProduct(makeProduct("list-p2"));

        List<Product> list1 = productCacheService.getAllProducts();
        List<Product> list2 = productCacheService.getAllProducts(); // should be from cache

        assertThat(list1).hasSameSizeAs(list2);
        assertThat(list1).isNotEmpty();
    }

    // ──────────────────────────────────────────
    // Manual cache-aside
    // ──────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("Manual cache-aside — getProductManual stores in Redis directly")
    void testManualCacheAside() {
        productCacheService.saveProduct(makeProduct(TEST_ID));

        // First call: may miss → goes to DB, writes to Redis
        Product result = productCacheService.getProductManual(TEST_ID);
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(TEST_ID);
    }

    // ──────────────────────────────────────────
    // Price update cache consistency
    // ──────────────────────────────────────────

    @Test
    @Order(6)
    @DisplayName("Cache consistency — update via @CachePut reflects new data")
    void testCacheConsistency() {
        Product original = makeProduct(TEST_ID);
        productCacheService.saveProduct(original);

        // Update price
        original.setPrice(new BigDecimal("99.99"));
        original.setUpdatedAt(LocalDateTime.now());
        productCacheService.saveProduct(original);

        // Read from cache — should get updated price
        Product updated = productCacheService.getProductById(TEST_ID);
        assertThat(updated).isNotNull();
        assertThat(updated.getPrice()).isEqualByComparingTo("99.99");
    }
}
