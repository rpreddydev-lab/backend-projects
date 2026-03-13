package com.security.keycloak.controller;

import com.security.keycloak.model.Product;
import com.security.keycloak.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ProductController — Concept: URL + Method Level Security in Practice
 *
 * Security is enforced at two layers:
 *  1. URL layer (SecurityConfig): GET /api/products/** → authenticated()
 *  2. Method layer (ProductService): @PreAuthorize / @PostAuthorize per operation
 *
 * This separation of concerns means:
 *  - URL rules handle broad access patterns (public vs authenticated)
 *  - Method rules handle fine-grained ownership and role requirements
 *  - The controller itself is security-agnostic — cleaner code
 *
 * Error responses:
 *  - 401 Unauthorized → no token or invalid/expired token
 *  - 403 Forbidden    → valid token but insufficient role/ownership
 *  Both are returned by Spring Security automatically via ExceptionTranslationFilter.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** GET /api/products — any authenticated user */
    @GetMapping
    public List<Product> list() {
        return productService.findAll();
    }

    /** GET /api/products/{id} — any authenticated user; @PostAuthorize checks ownership */
    @GetMapping("/{id}")
    public ResponseEntity<Product> get(@PathVariable Long id) {
        Product product = productService.findById(id);
        return product != null ? ResponseEntity.ok(product) : ResponseEntity.notFound().build();
    }

    /** POST /api/products — requires ROLE_manager or ROLE_admin (@PreAuthorize in service) */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody Product product, Authentication authentication) {
        return productService.create(product, authentication);
    }

    /** PUT /api/products/{id} — admin or owning manager (@PreAuthorize in service) */
    @PutMapping("/{id}")
    public Product update(@PathVariable Long id,
                          @RequestBody Product updates,
                          Authentication authentication) {
        return productService.update(id, updates, authentication);
    }

    /** DELETE /api/products/{id} — ROLE_admin only (@PreAuthorize in service) */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        productService.delete(id, authentication);
    }
}
