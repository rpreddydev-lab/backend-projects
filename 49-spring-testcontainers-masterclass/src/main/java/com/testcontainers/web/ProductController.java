package com.testcontainers.web;

import com.testcontainers.dto.ProductRequest;
import com.testcontainers.dto.ProductResponse;
import com.testcontainers.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Slf4j
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ResponseEntity<List<ProductResponse>> findAll() {
        return ResponseEntity.ok(productService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findById(id));
    }

    @GetMapping("/by-price")
    public ResponseEntity<List<ProductResponse>> findByMaxPrice(
            @RequestParam BigDecimal maxPrice) {
        return ResponseEntity.ok(productService.findByMaxPrice(maxPrice));
    }

    @GetMapping("/in-stock")
    public ResponseEntity<List<ProductResponse>> findInStock() {
        return ResponseEntity.ok(productService.findInStock());
    }

    @GetMapping("/out-of-stock")
    public ResponseEntity<List<ProductResponse>> findOutOfStock() {
        return ResponseEntity.ok(productService.findOutOfStock());
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
