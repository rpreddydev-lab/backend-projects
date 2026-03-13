package com.caching.controller;

import com.caching.model.Product;
import com.caching.service.PriceService;
import com.caching.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final PriceService priceService;

    public ProductController(ProductService productService, PriceService priceService) {
        this.productService = productService;
        this.priceService = priceService;
    }

    // ─── Product CRUD ─────────────────────────────────────────────────────────

    @GetMapping
    public List<Product> getAllProducts() {
        return productService.getAllProducts();
    }

    @GetMapping("/{id}")
    public Product getProductById(@PathVariable Long id) {
        return productService.getProductById(id);
    }

    @GetMapping("/search")
    public List<Product> searchByName(@RequestParam String name) {
        return productService.searchProductsByName(name);
    }

    @GetMapping("/by-category/{categoryName}")
    public List<Product> getByCategory(@PathVariable String categoryName) {
        return productService.getProductsByCategory(categoryName);
    }

    @PostMapping
    public ResponseEntity<Product> createProduct(@RequestBody Map<String, Object> body) {
        Product created = productService.createProduct(
                (String) body.get("name"),
                new BigDecimal(body.get("price").toString()),
                (Integer) body.get("stock"),
                Long.valueOf(body.get("categoryId").toString())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public Product updateProduct(@PathVariable Long id,
                                  @RequestBody Map<String, Object> body) {
        return productService.updateProduct(
                id,
                (String) body.get("name"),
                new BigDecimal(body.get("price").toString()),
                (Integer) body.get("stock")
        );
    }

    @PatchMapping("/{id}/price")
    public Product updatePrice(@PathVariable Long id,
                                @RequestBody Map<String, Object> body) {
        return productService.updatePrice(id,
                new BigDecimal(body.get("price").toString()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Price endpoints ──────────────────────────────────────────────────────

    @GetMapping("/{id}/live-price")
    public Map<String, Object> getLivePrice(@PathVariable Long id) {
        BigDecimal price = priceService.getLivePrice(id);
        return Map.of("productId", id, "livePrice", price);
    }

    @GetMapping("/{id}/discounted-price")
    public Map<String, Object> getDiscountedPrice(@PathVariable Long id,
                                                   @RequestParam String customerId) {
        BigDecimal price = priceService.getDiscountedPrice(id, customerId);
        return Map.of("productId", id, "customerId", customerId, "discountedPrice", price);
    }

    // ─── Cache management ─────────────────────────────────────────────────────

    @PostMapping("/cache/warmup")
    public Map<String, String> warmupCache() {
        productService.warmupCache();
        return Map.of("status", "Cache warm-up complete");
    }
}
