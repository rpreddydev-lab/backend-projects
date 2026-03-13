package com.openapi.api;

import com.openapi.dto.ApiError;
import com.openapi.dto.ProductRequest;
import com.openapi.dto.ProductResponse;
import com.openapi.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Product CRUD — v1 public API.
 *
 * Demonstrates:
 *  - @Tag          : logical grouping in Swagger UI
 *  - @Operation    : summary + description per endpoint
 *  - @ApiResponses : document 200/201/400/404 responses with schema refs
 *  - @Parameter    : document path/query parameters
 *  - @SecurityRequirement: annotate which endpoints require auth
 */
@Tag(name = "Products", description = "Catalogue product management — CRUD operations")
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "List all products",
               description = "Returns the full product catalogue. Use the `/active` or `/category/{category}` sub-resources to filter.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product list retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))))
    })
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ProductResponse> findAll() {
        return productService.findAll();
    }

    @Operation(summary = "Get product by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product found",
                    content = @Content(schema = @Schema(implementation = ProductResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ProductResponse findById(
            @Parameter(description = "Product ID", example = "1", required = true)
            @PathVariable Long id) {
        return productService.findById(id);
    }

    @Operation(summary = "Get product by SKU",
               description = "Look up a product by its unique stock-keeping unit code.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product found",
                    content = @Content(schema = @Schema(implementation = ProductResponse.class))),
            @ApiResponse(responseCode = "404", description = "No product with that SKU",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping(value = "/sku/{sku}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ProductResponse findBySku(
            @Parameter(description = "SKU code", example = "KB-WL-001", required = true)
            @PathVariable String sku) {
        return productService.findBySku(sku);
    }

    @Operation(summary = "List active products")
    @ApiResponse(responseCode = "200", description = "Active product list",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))))
    @GetMapping(value = "/active", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ProductResponse> findActive() {
        return productService.findActive();
    }

    @Operation(summary = "List products by category")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Products in category",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))))
    })
    @GetMapping(value = "/category/{category}", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ProductResponse> findByCategory(
            @Parameter(description = "Category name", example = "Electronics", required = true)
            @PathVariable String category) {
        return productService.findByCategory(category);
    }

    @Operation(summary = "Create a new product",
               description = "Creates a product entry in the catalogue. SKU must be unique.",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Product created",
                    content = @Content(schema = @Schema(implementation = ProductResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error or duplicate SKU",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.create(request));
    }

    @Operation(summary = "Update an existing product",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product updated",
                    content = @Content(schema = @Schema(implementation = ProductResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ProductResponse update(
            @Parameter(description = "Product ID", example = "1", required = true)
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @Operation(summary = "Delete a product",
               security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product deleted"),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Product ID", example = "1", required = true)
            @PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
