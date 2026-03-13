package com.i18n.controller;

import com.i18n.dto.ApiResponse;
import com.i18n.dto.ProductDto;
import com.i18n.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * REST API for products – showcases:
 * <ul>
 *   <li>Locale-aware success / error messages</li>
 *   <li>MessageFormat pluralization via {@code product.items} key</li>
 *   <li>Bean-validation with locale-aware constraint violation messages</li>
 * </ul>
 *
 * <pre>
 * GET  /api/products              → list products
 * GET  /api/products/{id}         → get product by id
 * POST /api/products              → create product (validates body)
 * DELETE /api/products/{id}       → delete product
 * GET  /api/products/count        → pluralized item count
 * </pre>
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final MessageService messageService;

    // ── In-memory store (no DB needed for this demo) ──────────────────────────
    private final Map<Long, ProductDto> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1);

    public ProductController(MessageService messageService) {
        this.messageService = messageService;
        // Seed some sample products
        seed();
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProductDto>>> listAll(Locale locale) {
        List<ProductDto> products = new ArrayList<>(store.values());
        return ResponseEntity.ok(ApiResponse.ok(products, locale.toLanguageTag()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductDto>> getById(
            @PathVariable long id, Locale locale) {

        ProductDto product = store.get(id);
        if (product == null) {
            String msg = messageService.getMessage("error.notFound", locale,
                    "Product#" + id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(msg, locale.toLanguageTag()));
        }
        return ResponseEntity.ok(ApiResponse.ok(product, locale.toLanguageTag()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductDto>> create(
            @Valid @RequestBody ProductDto dto, Locale locale) {

        long id = idGen.getAndIncrement();
        store.put(id, dto);
        String msg = messageService.getMessage("success.created", locale, "Product");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(dto, msg, locale.toLanguageTag()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable long id, Locale locale) {

        if (store.remove(id) == null) {
            String msg = messageService.getMessage("error.notFound", locale,
                    "Product#" + id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(msg, locale.toLanguageTag()));
        }
        String msg = messageService.getMessage("success.deleted", locale, "Product");
        return ResponseEntity.ok(ApiResponse.ok(null, msg, locale.toLanguageTag()));
    }

    /**
     * Demonstrates {@code {0,choice,...}} pluralization from the
     * {@code product.items} message key.
     */
    @GetMapping("/count")
    public ResponseEntity<ApiResponse<Map<String, String>>> count(
            @RequestParam(defaultValue = "0") long n,
            Locale locale) {

        String items = messageService.getMessage("product.items", locale, n);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("count", String.valueOf(n), "label", items),
                locale.toLanguageTag()
        ));
    }

    // ── Seed ──────────────────────────────────────────────────────────────────

    private void seed() {
        store.put(idGen.getAndIncrement(),
                new ProductDto("Laptop Pro 15",
                        "High-performance laptop with 32 GB RAM",
                        new BigDecimal("1299.99"), "Electronics", 10));
        store.put(idGen.getAndIncrement(),
                new ProductDto("Wireless Mouse",
                        "Ergonomic wireless mouse with long battery life",
                        new BigDecimal("29.99"), "Accessories", 50));
        store.put(idGen.getAndIncrement(),
                new ProductDto("Spring Boot Masterclass",
                        "Comprehensive Spring Boot course",
                        new BigDecimal("49.99"), "Education", 100));
    }
}
