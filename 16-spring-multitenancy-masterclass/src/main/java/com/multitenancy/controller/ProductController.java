package com.multitenancy.controller;

import com.multitenancy.entity.Product;
import com.multitenancy.service.ProductService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Product REST controller.
 * The tenant is automatically set per request via TenantInterceptor (X-Tenant-ID header).
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<Product> listProducts(@RequestParam(required = false) String search) {
        return search != null ? productService.search(search) : productService.findAll();
    }

    @GetMapping("/{id}")
    public Product getProduct(@PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping
    public ResponseEntity<Product> createProduct(@RequestBody CreateProductRequest req) {
        Product p = productService.create(req.name(), req.description(), req.price(), req.stock());
        return ResponseEntity.status(HttpStatus.CREATED).body(p);
    }

    @PutMapping("/{id}")
    public Product updateProduct(@PathVariable Long id,
                                  @RequestBody UpdateProductRequest req) {
        return productService.update(id, req.name(), req.description(), req.price(), req.stock());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id) {
        productService.delete(id);
    }

    @GetMapping("/count")
    public long count() {
        return productService.count();
    }

    public record CreateProductRequest(
            @NotBlank String name,
            String description,
            @Positive Double price,
            Integer stock
    ) {}

    public record UpdateProductRequest(
            String name,
            String description,
            Double price,
            Integer stock
    ) {}
}
