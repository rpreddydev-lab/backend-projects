package com.versioning.web;

import com.versioning.dto.*;
import com.versioning.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

/**
 * Strategy 1: URL Path Versioning
 *
 * <p>Each version is a distinct URL prefix:</p>
 * <pre>
 *   GET /api/v1/products      → ProductResponseV1 (id, name, price)
 *   GET /api/v2/products      → ProductResponseV2 (+ category)
 *   GET /api/v3/products      → ProductResponseV3 (+ description, tags)
 * </pre>
 *
 * <p>Pros: Easy to browse, cacheable, explicit in URLs.</p>
 * <p>Cons: URL proliferation; /v1 paths live forever.</p>
 *
 * <p>Deprecation: v1 responses include a {@code Deprecation} header.</p>
 */
@RestController
@RequiredArgsConstructor
public class UrlVersioningController {

    private final ProductService productService;

    // ─── V1 (deprecated) ─────────────────────────────────────────

    @GetMapping("/api/v1/products")
    public ResponseEntity<List<ProductResponseV1>> getAllV1() {
        return ResponseEntity.ok()
                .header("Deprecation", "true")
                .header("Sunset", "Sat, 31 Dec 2025 23:59:59 GMT")
                .header("Link", "</api/v3/products>; rel=\"successor-version\"")
                .body(productService.findAllV1());
    }

    @GetMapping("/api/v1/products/{id}")
    public ResponseEntity<ProductResponseV1> getByIdV1(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("Deprecation", "true")
                .body(productService.findByIdV1(id));
    }

    // ─── V2 ──────────────────────────────────────────────────────

    @GetMapping("/api/v2/products")
    public ResponseEntity<List<ProductResponseV2>> getAllV2() {
        return ResponseEntity.ok(productService.findAllV2());
    }

    @GetMapping("/api/v2/products/{id}")
    public ResponseEntity<ProductResponseV2> getByIdV2(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findByIdV2(id));
    }

    // ─── V3 (current) ────────────────────────────────────────────

    @GetMapping("/api/v3/products")
    public ResponseEntity<List<ProductResponseV3>> getAllV3() {
        return ResponseEntity.ok(productService.findAllV3());
    }

    @GetMapping("/api/v3/products/{id}")
    public ResponseEntity<ProductResponseV3> getByIdV3(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findByIdV3(id));
    }

    @PostMapping("/api/v3/products")
    public ResponseEntity<ProductResponseV3> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request));
    }

    @DeleteMapping("/api/v3/products/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
