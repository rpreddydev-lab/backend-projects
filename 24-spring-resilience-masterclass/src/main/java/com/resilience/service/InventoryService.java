package com.resilience.service;

import com.resilience.client.ExternalPaymentClient;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Demonstrates the Bulkhead pattern.
 *
 * Bulkhead isolates a section of the system so that failures in one area
 * don't cascade and exhaust all resources.
 *
 * Two types demonstrated:
 *
 * 1. SemaphoreBulkhead (default):
 *    - Limits concurrent calls by counting semaphore permits
 *    - Configured: maxConcurrentCalls=3, maxWaitDuration=0
 *    - When full → BulkheadFullException → fallback
 *
 * 2. ThreadPoolBulkhead (type=THREADPOOL):
 *    - Executes calls on a dedicated thread pool
 *    - Returns CompletableFuture<String>
 *    - Configured: coreThreadPoolSize=2, maxThreadPoolSize=4, queueCapacity=2
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);
    private static final String BH_NAME = "inventoryService";
    private static final String BH_TP_NAME = "inventoryServiceTP";

    private final ExternalPaymentClient paymentClient;

    public InventoryService(ExternalPaymentClient paymentClient) {
        this.paymentClient = paymentClient;
    }

    /**
     * SemaphoreBulkhead — only 3 concurrent calls allowed.
     * Excess calls get the fallback immediately.
     */
    @Bulkhead(name = BH_NAME, fallbackMethod = "inventoryFallback")
    public String checkStock(String productId) {
        log.info("Checking stock for product: {}", productId);
        // Simulate some processing time
        try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return paymentClient.checkInventory(productId);
    }

    public String inventoryFallback(String productId, Throwable ex) {
        log.warn("Bulkhead full for inventoryService — using cached data. Cause: {}", ex.getMessage());
        return "BULKHEAD_FALLBACK: cached stock for product " + productId;
    }

    /**
     * ThreadPoolBulkhead — executes on a separate bounded thread pool.
     * Must return CompletableFuture for ThreadPool type.
     */
    @Bulkhead(name = BH_TP_NAME, type = Bulkhead.Type.THREADPOOL, fallbackMethod = "reserveFallback")
    public java.util.concurrent.CompletableFuture<String> reserveStock(String productId, int qty) {
        log.info("Reserving {} units of product: {}", qty, productId);
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "RESERVED: " + qty + " units of " + productId;
        });
    }

    public java.util.concurrent.CompletableFuture<String> reserveFallback(
            String productId, int qty, Throwable ex) {
        log.warn("ThreadPool bulkhead full — reservation queued. Cause: {}", ex.getMessage());
        return java.util.concurrent.CompletableFuture.completedFuture(
                "QUEUED: reservation for " + qty + " x " + productId + " will be processed later");
    }
}
