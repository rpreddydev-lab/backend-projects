package com.caching.service;

import com.caching.exception.ResourceNotFoundException;
import com.caching.model.Category;
import com.caching.model.Product;
import com.caching.repository.CategoryRepository;
import com.caching.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.cache.annotation.*;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * ProductService — demonstrates the full Spring Cache annotation suite:
 *
 * 1. @Cacheable        — read-through: return from cache or load and cache
 * 2. @CachePut         — always executes, always updates cache (write-through)
 * 3. @CacheEvict       — invalidate specific or all entries
 * 4. @Caching          — compose multiple cache operations on one method
 * 5. condition / unless — conditional caching
 * 6. Custom key expressions (#param, #result, SpEL)
 */
@Service
public class ProductService implements ApplicationContextAware {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    private ApplicationContext applicationContext;
    private ProductService self() {
        return applicationContext.getBean(ProductService.class);
    }

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    // ─── @Cacheable ───────────────────────────────────────────────────────────

    /**
     * Cache-aside: check cache first, on miss load from DB and populate cache.
     * Key = product ID. Unless product has 0 stock (volatile — don't cache).
     */
    @Cacheable(cacheNames = "products", key = "#id",
               unless = "#result.stock == 0")
    public Product getProductById(Long id) {
        log.info("[DB HIT] Loading product {} from database", id);
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    /**
     * Cache all products under a fixed key.
     * unless = don't cache empty results.
     */
    @Cacheable(cacheNames = "products", key = "'all'",
               unless = "#result.isEmpty()")
    public List<Product> getAllProducts() {
        log.info("[DB HIT] Loading all products from database");
        return productRepository.findAll();
    }

    /**
     * Search results cached in a separate "product-search" cache.
     * Key = search term (lowercased for normalization).
     */
    @Cacheable(cacheNames = "product-search", key = "#name.toLowerCase()")
    public List<Product> searchProductsByName(String name) {
        log.info("[DB HIT] Searching products by name: '{}'", name);
        return productRepository.findByNameContainingIgnoreCase(name);
    }

    /**
     * Products by category — stored in "category-products" cache.
     * Key = category name (lowercased).
     */
    @Cacheable(cacheNames = "category-products", key = "#categoryName.toLowerCase()")
    public List<Product> getProductsByCategory(String categoryName) {
        log.info("[DB HIT] Loading products for category: '{}'", categoryName);
        return productRepository.findByCategoryName(categoryName);
    }

    // ─── @CachePut ────────────────────────────────────────────────────────────

    /**
     * @CachePut — write-through pattern:
     * Always saves to DB AND updates the "products" cache with the fresh value.
     * Unlike @Cacheable, this never skips execution.
     */
    @Transactional
    @CachePut(cacheNames = "products", key = "#result.id")
    public Product createProduct(String name, BigDecimal price, Integer stock, Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        Product product = new Product(name, price, stock, category);
        Product saved = productRepository.save(product);
        log.info("Created product '{}' (id={}) — cached immediately via @CachePut", name, saved.getId());
        return saved;
    }

    /**
     * @Caching — combine @CachePut (update "products" by ID) and
     * @CacheEvict (clear the 'all' list and search/category caches that may be stale).
     */
    @Transactional
    @Caching(
        put    = { @CachePut(cacheNames = "products", key = "#id") },
        evict  = {
            @CacheEvict(cacheNames = "products",          key = "'all'"),
            @CacheEvict(cacheNames = "product-search",    allEntries = true),
            @CacheEvict(cacheNames = "category-products", allEntries = true),
            @CacheEvict(cacheNames = "prices",            key = "#id")
        }
    )
    public Product updateProduct(Long id, String name, BigDecimal price, Integer stock) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        product.setName(name);
        product.setPrice(price);
        product.setStock(stock);
        Product updated = productRepository.save(product);
        log.info("Updated product {} — cache updated via @Caching", id);
        return updated;
    }

    /**
     * Update only the price. @CachePut on 'products' cache + evict 'prices'.
     */
    @Transactional
    @Caching(
        put   = { @CachePut(cacheNames = "products", key = "#id") },
        evict = { @CacheEvict(cacheNames = "prices", key = "#id") }
    )
    public Product updatePrice(Long id, BigDecimal newPrice) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        product.setPrice(newPrice);
        Product updated = productRepository.save(product);
        log.info("Updated price for product {} → {} — 'prices' cache evicted", id, newPrice);
        return updated;
    }

    // ─── @CacheEvict ──────────────────────────────────────────────────────────

    /**
     * Evict all caches related to this product on delete.
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "products",          key = "#id"),
        @CacheEvict(cacheNames = "products",          key = "'all'"),
        @CacheEvict(cacheNames = "product-search",    allEntries = true),
        @CacheEvict(cacheNames = "category-products", allEntries = true),
        @CacheEvict(cacheNames = "prices",            key = "#id")
    })
    public void deleteProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
        productRepository.delete(product);
        log.info("Deleted product {} — all related cache entries evicted", id);
    }

    /**
     * Warm up all product caches — load all products from DB and populate cache.
     * Useful on application startup or after a deploy.
     * @CachePut cannot be used here (no single key), so we manually call getProductById
     * which will populate the cache via @Cacheable.
     */
    public void warmupCache() {
        log.info("Starting cache warm-up for all products...");
        List<Product> all = productRepository.findAll();
        // Force each product through the @Cacheable proxy (via ApplicationContext to avoid self-invocation bypass)
        all.forEach(p -> self().getProductById(p.getId()));
        log.info("Cache warm-up complete. Cached {} products.", all.size());
    }
}
