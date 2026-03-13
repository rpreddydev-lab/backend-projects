package com.versioning.web;

import com.versioning.dto.*;
import com.versioning.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Strategy 3: Content Negotiation (Accept Header) Versioning
 *
 * <p>Same URL, version embedded in media type:</p>
 * <pre>
 *   GET /api/products/media  Accept: application/vnd.company.product-v1+json  → V1
 *   GET /api/products/media  Accept: application/vnd.company.product-v2+json  → V2
 *   GET /api/products/media  Accept: application/vnd.company.product-v3+json  → V3
 *   GET /api/products/media  Accept: application/json                         → V3 (default)
 * </pre>
 *
 * <p>Pros: Truly RESTful (resources have one URI), version is a client concern.</p>
 * <p>Cons: Harder to test; requires custom media type registration or documentation.</p>
 */
@RestController
@RequestMapping("/api/products/media")
@RequiredArgsConstructor
public class ContentNegotiationVersioningController {

    static final String MEDIA_V1 = "application/vnd.company.product-v1+json";
    static final String MEDIA_V2 = "application/vnd.company.product-v2+json";
    static final String MEDIA_V3 = "application/vnd.company.product-v3+json";

    private final ProductService productService;

    @GetMapping(produces = MEDIA_V1)
    public ResponseEntity<List<ProductResponseV1>> getAllV1() {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V1)
                .body(productService.findAllV1());
    }

    @GetMapping(produces = MEDIA_V2)
    public ResponseEntity<List<ProductResponseV2>> getAllV2() {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V2)
                .body(productService.findAllV2());
    }

    @GetMapping(produces = {MEDIA_V3, "application/json"})
    public ResponseEntity<List<ProductResponseV3>> getAllV3() {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V3)
                .body(productService.findAllV3());
    }

    @GetMapping(value = "/{id}", produces = MEDIA_V1)
    public ResponseEntity<ProductResponseV1> getByIdV1(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V1)
                .body(productService.findByIdV1(id));
    }

    @GetMapping(value = "/{id}", produces = MEDIA_V2)
    public ResponseEntity<ProductResponseV2> getByIdV2(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V2)
                .body(productService.findByIdV2(id));
    }

    @GetMapping(value = "/{id}", produces = {MEDIA_V3, "application/json"})
    public ResponseEntity<ProductResponseV3> getByIdV3(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("Content-Type", MEDIA_V3)
                .body(productService.findByIdV3(id));
    }
}
