package com.openapi.api;

import com.openapi.dto.ApiError;
import com.openapi.dto.ProductResponse;
import com.openapi.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin-only endpoints — served under /api/admin/** and documented
 * in the "admin" GroupedOpenApi group.
 *
 * Demonstrates that different API groups can target different path prefixes.
 */
@Tag(name = "Admin", description = "Administrative operations — requires elevated privileges")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ProductService productService;

    public AdminController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "List all products (admin view)",
               description = "Returns the full catalogue including inactive products.",
               security = @SecurityRequirement(name = "apiKeyAuth"))
    @ApiResponse(responseCode = "200", description = "Full catalogue",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))))
    @GetMapping(value = "/products", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ProductResponse> allProducts() {
        return productService.findAll();
    }

    @Operation(summary = "Service health summary",
               description = "Returns basic operational statistics.",
               security = @SecurityRequirement(name = "apiKeyAuth"))
    @ApiResponse(responseCode = "200", description = "Health summary map",
            content = @Content(schema = @Schema(implementation = Map.class)))
    @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> health() {
        long productCount = productService.findAll().size();
        return Map.of(
                "status", "UP",
                "productCount", productCount,
                "timestamp", java.time.Instant.now().toString()
        );
    }

    @Operation(summary = "Toggle product active flag",
               description = "Flips the `active` flag on a product without a full update.",
               security = @SecurityRequirement(name = "apiKeyAuth"))
    @ApiResponse(responseCode = "200", description = "Product with updated active flag",
            content = @Content(schema = @Schema(implementation = ProductResponse.class)))
    @ApiResponse(responseCode = "404", description = "Product not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PatchMapping(value = "/products/{id}/toggle-active", produces = MediaType.APPLICATION_JSON_VALUE)
    public ProductResponse toggleActive(@PathVariable Long id) {
        ProductResponse p = productService.findById(id);
        com.openapi.dto.ProductRequest req = new com.openapi.dto.ProductRequest();
        req.setName(p.getName());
        req.setDescription(p.getDescription());
        req.setSku(p.getSku());
        req.setPrice(p.getPrice());
        req.setStockQuantity(p.getStockQuantity());
        req.setCategory(p.getCategory());
        req.setActive(!p.isActive());
        return productService.update(id, req);
    }
}
