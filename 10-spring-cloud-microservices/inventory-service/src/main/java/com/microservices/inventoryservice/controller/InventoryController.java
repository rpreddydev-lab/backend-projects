package com.microservices.inventoryservice.controller;

import com.microservices.inventoryservice.dto.InventoryResponse;
import com.microservices.inventoryservice.service.InventoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** Called by order-service Feign client to check stock. */
    @GetMapping("/{productCode}/check")
    public ResponseEntity<InventoryResponse> checkAvailability(
            @PathVariable String productCode,
            @RequestParam int quantity) {
        return ResponseEntity.ok(inventoryService.checkAvailability(productCode, quantity));
    }

    /** Called by order-service Feign client to reserve stock. */
    @PutMapping("/{productCode}/reserve")
    public ResponseEntity<InventoryResponse> reserveStock(
            @PathVariable String productCode,
            @RequestParam int quantity) {
        return ResponseEntity.ok(inventoryService.reserveStock(productCode, quantity));
    }

    /** Admin endpoint — view low-stock products. */
    @GetMapping("/low-stock")
    public ResponseEntity<List<InventoryResponse>> getLowStockItems() {
        return ResponseEntity.ok(inventoryService.getLowStockItems());
    }
}
