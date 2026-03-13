package com.mongodb.controller;

import com.mongodb.dto.AddReviewRequest;
import com.mongodb.dto.CategorySalesResult;
import com.mongodb.dto.CreateProductRequest;
import com.mongodb.model.Product;
import com.mongodb.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * ProductController — REST API for product management.
 *
 * Endpoints:
 *   POST   /api/products                   → create product
 *   GET    /api/products                   → list (paginated)
 *   GET    /api/products/{id}              → get by ID
 *   GET    /api/products/sku/{sku}         → get by SKU
 *   GET    /api/products/category/{code}   → filter by category (paginated)
 *   GET    /api/products/search?q=         → full-text search
 *   GET    /api/products/price-range?min=&max= → price range filter
 *   GET    /api/products/low-stock?threshold= → low stock alert
 *   POST   /api/products/{id}/reviews      → add review
 *   POST   /api/products/{id}/tags/{slug}  → add tag (@DBRef)
 *   PUT    /api/products/{sku}/stock       → upsert stock (MongoTemplate)
 *   POST   /api/products/{sku}/decrement-stock → findAndModify
 *   GET    /api/products/aggregation/category-stats → aggregation pipeline
 *   GET    /api/products/aggregation/most-expensive → top price per category
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<Product> create(@RequestBody CreateProductRequest request) {
        return ResponseEntity.status(201).body(productService.createProduct(request));
    }

    @GetMapping
    public Page<Product> list(@PageableDefault(size = 10, sort = "name") Pageable pageable) {
        return productService.findAll(pageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getById(@PathVariable String id) {
        return productService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/sku/{sku}")
    public ResponseEntity<Product> getBySku(@PathVariable String sku) {
        return productService.findBySku(sku)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/category/{code}")
    public Page<Product> byCategory(@PathVariable String code,
                                     @PageableDefault(size = 10) Pageable pageable) {
        return productService.findByCategory(code, pageable);
    }

    @GetMapping("/search")
    public List<Product> textSearch(@RequestParam String q) {
        return productService.textSearch(q);
    }

    @GetMapping("/price-range")
    public List<Product> priceRange(@RequestParam BigDecimal min, @RequestParam BigDecimal max) {
        return productService.findByPriceRange(min, max);
    }

    @GetMapping("/affordable")
    public List<Product> affordable(@RequestParam BigDecimal maxPrice) {
        return productService.findAffordableInStock(maxPrice);
    }

    @GetMapping("/low-stock")
    public List<Product> lowStock(@RequestParam(defaultValue = "5") int threshold) {
        return productService.findLowStock(threshold);
    }

    @GetMapping("/by-rating")
    public List<Product> byMinRating(@RequestParam(defaultValue = "4") int minRating) {
        return productService.findByMinReviewRating(minRating);
    }

    @PostMapping("/{id}/reviews")
    public Product addReview(@PathVariable String id, @RequestBody AddReviewRequest req) {
        return productService.addReview(id, req);
    }

    @PostMapping("/{id}/tags/{slug}")
    public Product addTag(@PathVariable String id, @PathVariable String slug) {
        return productService.addTag(id, slug);
    }

    @PutMapping("/{sku}/stock")
    public Map<String, Object> upsertStock(@PathVariable String sku,
                                            @RequestParam int quantity) {
        productService.upsertStock(sku, quantity);
        return Map.of("sku", sku, "newStock", quantity, "operation", "upsert");
    }

    @PostMapping("/{sku}/decrement-stock")
    public ResponseEntity<?> decrementStock(@PathVariable String sku,
                                             @RequestParam int quantity) {
        return productService.decrementStock(sku, quantity)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElse(ResponseEntity.badRequest()
                        .body(Map.of("error", "Insufficient stock for sku=" + sku)));
    }

    @GetMapping("/aggregation/category-stats")
    public List<CategorySalesResult> categoryStats() {
        return productService.aggregateCategoryStats();
    }

    @GetMapping("/aggregation/most-expensive")
    public List<Product> mostExpensivePerCategory() {
        return productService.findMostExpensivePerCategory();
    }
}
