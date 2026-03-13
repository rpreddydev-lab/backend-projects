package com.redis.masterclass.controller;

import com.redis.masterclass.cache.ProductCacheService;
import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.dto.CreateProductRequest;
import com.redis.masterclass.model.Product;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ProductController — REST API for product CRUD with Redis @Cacheable demo
 *
 * Endpoints:
 *   GET  /api/products         → list all (cached with @Cacheable)
 *   GET  /api/products/{id}    → get by ID (cached with @Cacheable)
 *   POST /api/products         → create (cache write-through with @CachePut)
 *   PUT  /api/products/{id}    → update (cache write-through with @CachePut)
 *   DELETE /api/products/{id}  → delete (evict from cache with @CacheEvict)
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductCacheService productCacheService;

    public ProductController(ProductCacheService productCacheService) {
        this.productCacheService = productCacheService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Product>>> listAll() {
        List<Product> products = productCacheService.getAllProducts();
        return ResponseEntity.ok(ApiResponse.ok(products));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Product>> getById(@PathVariable String id) {
        Product product = productCacheService.getProductById(id);
        if (product == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Product not found: " + id));
        }
        return ResponseEntity.ok(ApiResponse.ok(product));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Product>> create(
            @Valid @RequestBody CreateProductRequest req) {
        Product product = new Product();
        product.setId(req.getId());
        product.setName(req.getName());
        product.setCategory(req.getCategory());
        product.setPrice(req.getPrice());
        product.setStock(req.getStock());
        product.setDescription(req.getDescription() != null ? req.getDescription() : "");
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(LocalDateTime.now());

        Product saved = productCacheService.saveProduct(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Product created", saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Product>> update(
            @PathVariable String id,
            @RequestBody CreateProductRequest req) {
        Product product = productCacheService.getProductById(id);
        if (product == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Product not found: " + id));
        }
        if (req.getName()        != null) product.setName(req.getName());
        if (req.getCategory()    != null) product.setCategory(req.getCategory());
        if (req.getPrice()       != null) product.setPrice(req.getPrice());
        if (req.getStock()       > 0)     product.setStock(req.getStock());
        if (req.getDescription() != null) product.setDescription(req.getDescription());
        product.setUpdatedAt(LocalDateTime.now());

        Product saved = productCacheService.saveProduct(product);
        return ResponseEntity.ok(ApiResponse.ok("Product updated", saved));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String id) {
        productCacheService.deleteProduct(id);
        return ResponseEntity.ok(ApiResponse.ok("Product deleted", null));
    }

    /** Manual cache eviction endpoint (for demo purposes) */
    @DeleteMapping("/{id}/cache")
    public ResponseEntity<ApiResponse<Void>> evictCache(@PathVariable String id) {
        productCacheService.evictManual(id);
        return ResponseEntity.ok(ApiResponse.ok("Cache evicted for product: " + id, null));
    }
}
