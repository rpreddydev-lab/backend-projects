package com.microservices.inventoryservice.service;

import com.microservices.inventoryservice.dto.InventoryResponse;
import com.microservices.inventoryservice.exception.ProductNotFoundException;
import com.microservices.inventoryservice.model.InventoryItem;
import com.microservices.inventoryservice.repository.InventoryRepository;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Inventory business logic.
 *
 * <p><strong>Spring Cloud Bus + {@code @RefreshScope} demo:</strong>
 * This bean is annotated with {@code @RefreshScope}. When the config-server
 * receives {@code POST /actuator/busrefresh}, it publishes a Kafka event.
 * All services receive it and destroy+recreate any {@code @RefreshScope} beans,
 * picking up the new values for {@code inventory.max-reserve-quantity} and
 * {@code inventory.low-stock-threshold} — without restarting the JVM.
 */
@Service
@RefreshScope  // ← THIS IS THE KEY: bean is re-created when Cloud Bus fires a refresh
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;

    // These values are injected from Config Server.
    // After a busrefresh, the bean is recreated with updated values.
    @Value("${inventory.max-reserve-quantity:100}")
    private int maxReserveQuantity;

    @Value("${inventory.low-stock-threshold:10}")
    private int lowStockThreshold;

    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    public InventoryResponse checkAvailability(String productCode, int requestedQty) {
        InventoryItem item = inventoryRepository.findByProductCode(productCode)
            .orElseThrow(() -> new ProductNotFoundException(
                "Product not found: " + productCode));

        boolean inStock = item.getAvailableQuantity() >= requestedQty;
        log.debug("Stock check: product={} available={} requested={} inStock={}",
            productCode, item.getAvailableQuantity(), requestedQty, inStock);

        return toResponse(item, inStock,
            inStock ? "In stock" : "Insufficient stock");
    }

    /**
     * Reserve stock for an order.
     *
     * <p>{@code @RateLimiter} limits concurrent reservation calls to protect
     * the database from bulk reservation storms (e.g. flash sales).
     * Rate limit config is in application.yml under resilience4j.ratelimiter.
     *
     * <p>The {@code @Version} field on {@link InventoryItem} provides
     * optimistic locking — if two requests try to reserve the same item
     * concurrently, one will get an {@code OptimisticLockException} and retry.
     */
    @Transactional
    @RateLimiter(name = "reserveStock")
    public InventoryResponse reserveStock(String productCode, int quantity) {
        if (quantity > maxReserveQuantity) {
            throw new IllegalArgumentException(
                "Cannot reserve more than " + maxReserveQuantity + " units at once");
        }

        InventoryItem item = inventoryRepository.findByProductCode(productCode)
            .orElseThrow(() -> new ProductNotFoundException(productCode));

        if (item.getAvailableQuantity() < quantity) {
            return toResponse(item, false, "Insufficient stock for reservation");
        }

        item.setAvailableQuantity(item.getAvailableQuantity() - quantity);
        item.setReservedQuantity(item.getReservedQuantity() + quantity);
        InventoryItem saved = inventoryRepository.save(item);

        if (saved.getAvailableQuantity() <= lowStockThreshold) {
            log.warn("LOW STOCK ALERT: product={} available={}",
                productCode, saved.getAvailableQuantity());
        }

        return toResponse(saved, true, "Stock reserved successfully");
    }

    public List<InventoryResponse> getLowStockItems() {
        return inventoryRepository.findLowStockItems(lowStockThreshold)
            .stream()
            .map(i -> toResponse(i, i.getAvailableQuantity() > 0, "Low stock"))
            .toList();
    }

    private InventoryResponse toResponse(InventoryItem item, boolean inStock, String message) {
        InventoryResponse r = new InventoryResponse();
        r.setProductCode(item.getProductCode());
        r.setProductName(item.getProductName());
        r.setAvailableQuantity(item.getAvailableQuantity());
        r.setInStock(inStock);
        r.setMessage(message);
        return r;
    }
}
