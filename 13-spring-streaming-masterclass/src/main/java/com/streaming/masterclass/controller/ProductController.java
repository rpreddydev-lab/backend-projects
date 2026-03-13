package com.streaming.masterclass.controller;

import com.streaming.masterclass.domain.Product;
import com.streaming.masterclass.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Reactive REST controller for Product CRUD.
 *
 * Demonstrates:
 *  - @RestController with WebFlux (returns Flux/Mono — non-blocking)
 *  - Proper HTTP status codes via @ResponseStatus / HttpStatus
 *  - application/stream+json for streaming responses
 *  - Query parameter filtering
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** GET /api/products — returns all products as JSON array. */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<Product> getAllProducts() {
        return productService.getAllProducts();
    }

    /** GET /api/products/stream — streams products with 100ms delay (ndjson). */
    @GetMapping(value = "/stream", produces = MediaType.APPLICATION_NDJSON_VALUE)
    public Flux<Product> streamProducts() {
        return productService.streamAllProducts(Duration.ofMillis(100));
    }

    /** GET /api/products/{id} */
    @GetMapping("/{id}")
    public Mono<Product> getProduct(@PathVariable Long id) {
        return productService.getProductById(id);
    }

    /** GET /api/products?category=Electronics */
    @GetMapping(params = "category")
    public Flux<Product> getByCategory(@RequestParam String category) {
        return productService.getProductsByCategory(category);
    }

    /** GET /api/products/available */
    @GetMapping("/available")
    public Flux<Product> getAvailable() {
        return productService.getAvailableProducts();
    }

    /** GET /api/products/price-range?min=10&max=500 */
    @GetMapping("/price-range")
    public Flux<Product> getByPriceRange(@RequestParam double min, @RequestParam double max) {
        return productService.getProductsByPriceRange(min, max);
    }

    /** POST /api/products */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Product> createProduct(@Valid @RequestBody Product product) {
        return productService.createProduct(product);
    }

    /** PUT /api/products/{id} */
    @PutMapping("/{id}")
    public Mono<Product> updateProduct(@PathVariable Long id, @RequestBody Product product) {
        return productService.updateProduct(id, product);
    }

    /** DELETE /api/products/{id} */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteProduct(@PathVariable Long id) {
        return productService.deleteProduct(id);
    }

    /** GET /api/products/count?category=Electronics */
    @GetMapping("/count")
    public Mono<Long> countByCategory(@RequestParam String category) {
        return productService.countByCategory(category);
    }
}
