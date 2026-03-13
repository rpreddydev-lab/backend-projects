package com.restbestpractices.controller.v1;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.idempotency.IdempotencyStore;
import com.restbestpractices.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;

/**
 * API v1 — URL versioning.
 * Best practices demonstrated:
 *  - Consistent response structure
 *  - Idempotency key for POST
 *  - ETag support for caching
 *  - RFC 7807 ProblemDetail errors
 *  - Pagination with standardized headers
 */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "Products V1", description = "Product management — API version 1")
public class ProductControllerV1 {

    private final ProductService service;
    private final IdempotencyStore idempotencyStore;

    @GetMapping
    @Operation(summary = "List products with pagination")
    public ResponseEntity<Page<ProductDto>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sort) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(sort));
        Page<ProductDto> result = (category != null || minPrice != null || maxPrice != null)
                ? service.search(category, minPrice, maxPrice, pageable)
                : service.findAll(pageable);

        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(result.getTotalElements()))
                .body(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product by ID with ETag")
    public ResponseEntity<ProductDto> getById(@PathVariable Long id) {
        ProductDto dto = service.findById(id);
        // ETag based on version + updatedAt
        String etag = "\"v%d-%s\"".formatted(
                dto.getId(), dto.getUpdatedAt() != null ? dto.getUpdatedAt().toString() : "0");
        return ResponseEntity.ok().eTag(etag).body(dto);
    }

    @PostMapping
    @Operation(summary = "Create product — idempotent via Idempotency-Key header")
    public ResponseEntity<ProductDto> create(
            @Valid @RequestBody ProductDto dto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        // Idempotency check
        if (idempotencyKey != null && idempotencyStore.contains(idempotencyKey)) {
            return ResponseEntity.ok((ProductDto) idempotencyStore.find(idempotencyKey).get());
        }

        ProductDto created = service.create(dto);

        if (idempotencyKey != null) idempotencyStore.save(idempotencyKey, created);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Full update")
    public ResponseEntity<ProductDto> update(@PathVariable Long id, @Valid @RequestBody ProductDto dto) {
        return ResponseEntity.ok(service.update(id, dto));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Partial update — null fields ignored")
    public ResponseEntity<ProductDto> patch(@PathVariable Long id, @RequestBody ProductDto dto) {
        return ResponseEntity.ok(service.update(id, dto));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete product")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
