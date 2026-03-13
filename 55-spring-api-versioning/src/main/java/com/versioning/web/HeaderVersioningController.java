package com.versioning.web;

import com.versioning.dto.*;
import com.versioning.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Strategy 2: Request Header Versioning
 *
 * <p>Same URL, version selected via {@code API-Version} header:</p>
 * <pre>
 *   GET /api/products  API-Version: 1  → ProductResponseV1
 *   GET /api/products  API-Version: 2  → ProductResponseV2
 *   GET /api/products  API-Version: 3  → ProductResponseV3
 * </pre>
 *
 * <p>Pros: Clean URLs, easy to test with curl -H.</p>
 * <p>Cons: Not visible in browser address bar; harder to cache by URL.</p>
 *
 * <p>Missing/unknown header defaults to v3 (latest).</p>
 */
@RestController
@RequestMapping("/api/products/header")
@RequiredArgsConstructor
public class HeaderVersioningController {

    private final ProductService productService;

    @GetMapping(headers = "API-Version=1")
    public ResponseEntity<List<ProductResponseV1>> getAllV1() {
        return ResponseEntity.ok(productService.findAllV1());
    }

    @GetMapping(headers = "API-Version=2")
    public ResponseEntity<List<ProductResponseV2>> getAllV2() {
        return ResponseEntity.ok(productService.findAllV2());
    }

    @GetMapping
    public ResponseEntity<List<ProductResponseV3>> getAllDefault() {
        return ResponseEntity.ok(productService.findAllV3());
    }

    @GetMapping(value = "/{id}", headers = "API-Version=1")
    public ResponseEntity<ProductResponseV1> getByIdV1(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findByIdV1(id));
    }

    @GetMapping(value = "/{id}", headers = "API-Version=2")
    public ResponseEntity<ProductResponseV2> getByIdV2(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findByIdV2(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponseV3> getByIdDefault(@PathVariable Long id) {
        return ResponseEntity.ok(productService.findByIdV3(id));
    }
}
