package com.resilience.controller;

import com.resilience.model.Product;
import com.resilience.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API for Product + CircuitBreaker demos.
 *
 * Try these to see CircuitBreaker in action:
 *   GET  /api/products/{id}/inventory      → call external service (fails every 3rd)
 *   GET  /api/products/{id}/live-price     → call external service with CB
 *
 * Watch /actuator/health to see circuit state change:
 *   CLOSED → OPEN (after failure threshold) → HALF_OPEN (after waitDuration) → CLOSED/OPEN
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<Product> findAll() {
        return productService.findAll();
    }

    @GetMapping("/{id}")
    public Product findById(@PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping
    public Product create(@RequestBody Map<String, Object> body) {
        Product p = new Product(
                (String) body.get("name"),
                new BigDecimal(body.get("price").toString()),
                (Integer) body.get("stock")
        );
        return productService.save(p);
    }

    /** Demo: CircuitBreaker wraps external inventory check */
    @GetMapping("/{id}/inventory")
    public ResponseEntity<Map<String, String>> checkInventory(@PathVariable Long id) {
        String result = productService.checkInventory(id);
        return ResponseEntity.ok(Map.of("result", result));
    }

    /** Demo: CircuitBreaker wraps external live-price call */
    @GetMapping("/{id}/live-price")
    public ResponseEntity<Map<String, Object>> getLivePrice(@PathVariable Long id) {
        BigDecimal price = productService.getLivePrice(id);
        return ResponseEntity.ok(Map.of("productId", id, "livePrice", price));
    }
}
