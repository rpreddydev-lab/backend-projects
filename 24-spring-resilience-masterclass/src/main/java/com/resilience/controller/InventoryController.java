package com.resilience.controller;

import com.resilience.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST API for Inventory + Bulkhead demos.
 *
 * SemaphoreBulkhead: max 3 concurrent calls to checkStock.
 * ThreadPoolBulkhead: max 4 threads + queue of 2 for reserveStock.
 *
 * To demo: fire 6+ concurrent requests to /api/inventory/{id}/stock
 * and watch 3 succeed while the rest get the fallback immediately.
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** Demo: SemaphoreBulkhead — max 3 concurrent calls */
    @GetMapping("/{productId}/stock")
    public ResponseEntity<Map<String, String>> checkStock(@PathVariable String productId) {
        String result = inventoryService.checkStock(productId);
        return ResponseEntity.ok(Map.of("result", result));
    }

    /** Demo: ThreadPoolBulkhead — executes on dedicated thread pool */
    @PostMapping("/{productId}/reserve")
    public CompletableFuture<Map<String, String>> reserveStock(
            @PathVariable String productId,
            @RequestParam(defaultValue = "1") int quantity) {
        return inventoryService.reserveStock(productId, quantity)
                .thenApply(result -> Map.of("result", result));
    }
}
