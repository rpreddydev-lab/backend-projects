package com.cleanarch.web;

import com.cleanarch.application.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Web adapter — translates HTTP to/from use case commands and domain objects.
 *
 * <p>The controller knows nothing about JPA, databases, or Spring Data.
 * It only calls use cases and maps the results to HTTP responses.</p>
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final CreateProductUseCase createProductUseCase;
    private final GetProductUseCase getProductUseCase;
    private final ListProductsUseCase listProductsUseCase;
    private final UpdateProductUseCase updateProductUseCase;
    private final DeleteProductUseCase deleteProductUseCase;

    @GetMapping
    public ResponseEntity<List<ProductResponse>> findAll() {
        List<ProductResponse> responses = listProductsUseCase.execute()
                .stream().map(ProductResponse::from).toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ProductResponse.from(getProductUseCase.execute(id)));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        var command = new CreateProductUseCase.Command(
                request.getName(), request.getPrice(), request.getCategory());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ProductResponse.from(createProductUseCase.execute(command)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        var command = new UpdateProductUseCase.Command(
                id, request.getName(), request.getPrice(), request.getCategory());
        return ResponseEntity.ok(ProductResponse.from(updateProductUseCase.execute(command)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        deleteProductUseCase.execute(id);
        return ResponseEntity.noContent().build();
    }
}
