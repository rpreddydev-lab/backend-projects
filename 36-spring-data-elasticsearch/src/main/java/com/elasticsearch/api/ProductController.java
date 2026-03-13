package com.elasticsearch.api;

import com.elasticsearch.document.Product;
import com.elasticsearch.dto.ProductRequest;
import com.elasticsearch.dto.SearchResponse;
import com.elasticsearch.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for Product search and CRUD operations.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    // ── CRUD ──────────────────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<Product> create(@RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.save(request));
    }

    @GetMapping
    public List<Product> findAll() {
        return productService.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> findById(@PathVariable String id) {
        return productService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> update(@PathVariable String id,
                                          @RequestBody ProductRequest request) {
        try {
            return ResponseEntity.ok(productService.update(id, request));
        } catch (java.util.NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Derived queries ───────────────────────────────────────────────────

    @GetMapping("/category/{category}")
    public List<Product> byCategory(@PathVariable String category) {
        return productService.findByCategory(category);
    }

    @GetMapping("/price-range")
    public List<Product> byPriceRange(@RequestParam Double min,
                                      @RequestParam Double max) {
        return productService.findByPriceRange(min, max);
    }

    @GetMapping("/tag/{tag}")
    public List<Product> byTag(@PathVariable String tag) {
        return productService.findByTag(tag);
    }

    @GetMapping("/available")
    public Page<Product> available(@RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "10") int size) {
        return productService.findAvailablePaged(page, size);
    }

    // ── Full-text search ──────────────────────────────────────────────────

    /**
     * Full-text multi-match search across name and description.
     * Example: GET /api/products/search?q=laptop&page=0&size=10
     */
    @GetMapping("/search")
    public SearchResponse<Product> search(@RequestParam String q,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "10") int size) {
        return productService.search(q, page, size);
    }

    /**
     * Advanced bool query search.
     * Example: GET /api/products/search/advanced?keyword=phone&category=Electronics&minPrice=100&maxPrice=1000
     */
    @GetMapping("/search/advanced")
    public SearchResponse<Product> advancedSearch(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return productService.advancedSearch(keyword, category, minPrice, maxPrice, page, size);
    }

    // ── Aggregations ──────────────────────────────────────────────────────

    /**
     * Terms aggregation: product counts by category.
     * Example: GET /api/products/aggregations/categories
     */
    @GetMapping("/aggregations/categories")
    public Map<String, Long> aggregateByCategory() {
        return productService.aggregateByCategory();
    }

    // ── Bulk & index ops ──────────────────────────────────────────────────

    @PostMapping("/bulk")
    public ResponseEntity<Void> bulkIndex(@RequestBody List<ProductRequest> requests) {
        productService.bulkIndex(requests);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/index/recreate")
    public ResponseEntity<Void> recreateIndex() {
        productService.recreateIndex();
        return ResponseEntity.ok().build();
    }
}
