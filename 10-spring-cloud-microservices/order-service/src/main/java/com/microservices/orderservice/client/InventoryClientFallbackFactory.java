package com.microservices.orderservice.client;

import com.microservices.orderservice.dto.InventoryResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Feign fallback factory for {@link InventoryClient}.
 *
 * <p>Using {@code FallbackFactory} (instead of a plain fallback class) gives access
 * to the root cause exception, which is critical for logging and metrics:
 * <ul>
 *   <li>Circuit breaker OPEN — cause is {@code CallNotPermittedException}</li>
 *   <li>Timeout — cause is {@code TimeoutException}</li>
 *   <li>HTTP 5xx — cause is {@code FeignException.InternalServerError}</li>
 * </ul>
 *
 * <p>Returns safe defaults so order-service can degrade gracefully without crashing.
 */
@Component
public class InventoryClientFallbackFactory implements FallbackFactory<InventoryClient> {

    private static final Logger log = LoggerFactory.getLogger(InventoryClientFallbackFactory.class);

    @Override
    public InventoryClient create(Throwable cause) {
        log.warn("Inventory service fallback triggered: {}", cause.getMessage());

        return new InventoryClient() {

            @Override
            public InventoryResponse checkAvailability(String productCode, int quantity) {
                log.error("checkAvailability fallback for product={} qty={}: {}",
                    productCode, quantity, cause.getMessage());
                // Return "not available" so order is not confirmed
                return InventoryResponse.unavailable(productCode,
                    "Inventory service is temporarily unavailable");
            }

            @Override
            public InventoryResponse reserveStock(String productCode, int quantity) {
                log.error("reserveStock fallback for product={} qty={}: {}",
                    productCode, quantity, cause.getMessage());
                return InventoryResponse.unavailable(productCode,
                    "Inventory service is temporarily unavailable");
            }
        };
    }
}
