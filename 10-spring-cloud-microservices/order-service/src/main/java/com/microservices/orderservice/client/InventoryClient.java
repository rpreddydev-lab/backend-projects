package com.microservices.orderservice.client;

import com.microservices.orderservice.dto.InventoryResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Feign client for inventory-service.
 *
 * <p><strong>Spring Cloud concepts demonstrated:</strong>
 * <ul>
 *   <li>{@code @FeignClient(name="inventory-service")} — the {@code name} is resolved
 *       against the Eureka registry via Spring Cloud LoadBalancer. No hard-coded URLs.</li>
 *   <li>{@code fallbackFactory} — when the circuit is OPEN or a call fails,
 *       {@link InventoryClientFallbackFactory} returns a safe default response.</li>
 *   <li>{@code @CircuitBreaker} + {@code @Retry} annotations from Resilience4j
 *       wrap every outbound call transparently.</li>
 * </ul>
 *
 * <p>Feign automatically propagates Micrometer tracing headers ({@code traceparent},
 * {@code b3}) so inventory-service spans are linked to the order-service trace.
 */
@FeignClient(
    name = "inventory-service",
    fallbackFactory = InventoryClientFallbackFactory.class
)
public interface InventoryClient {

    /**
     * Check if a product is in stock.
     *
     * @param productCode the product SKU
     * @param quantity    required quantity
     * @return inventory availability response
     */
    @CircuitBreaker(name = "inventory-service")
    @Retry(name = "inventory-service")
    @GetMapping("/inventory/{productCode}/check")
    InventoryResponse checkAvailability(
        @PathVariable("productCode") String productCode,
        @RequestParam("quantity") int quantity
    );

    /**
     * Reserve stock for a confirmed order.
     *
     * @param productCode the product SKU
     * @param quantity    quantity to reserve
     * @return updated inventory response
     */
    @CircuitBreaker(name = "inventory-service")
    @PutMapping("/inventory/{productCode}/reserve")
    InventoryResponse reserveStock(
        @PathVariable("productCode") String productCode,
        @RequestParam("quantity") int quantity
    );
}
