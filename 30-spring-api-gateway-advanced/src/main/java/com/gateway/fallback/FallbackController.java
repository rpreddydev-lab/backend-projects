package com.gateway.fallback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * FallbackController — serves fallback responses when a circuit breaker opens
 * or an upstream service is unavailable.
 *
 * Each downstream service has a dedicated fallback endpoint.
 * The CircuitBreaker GatewayFilter in application.yml points to these paths
 * via the {@code fallbackUri: forward:/fallback/<service>} configuration.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    private static final Logger log = LoggerFactory.getLogger(FallbackController.class);

    @GetMapping("/user-service")
    public Mono<ResponseEntity<Map<String, Object>>> userServiceFallback() {
        log.warn("Circuit open — user-service fallback triggered");
        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(fallbackBody("user-service", "User service is temporarily unavailable. Please try again later.")));
    }

    @GetMapping("/order-service")
    public Mono<ResponseEntity<Map<String, Object>>> orderServiceFallback() {
        log.warn("Circuit open — order-service fallback triggered");
        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(fallbackBody("order-service", "Order service is temporarily unavailable. Your order has not been placed.")));
    }

    @GetMapping("/product-service")
    public Mono<ResponseEntity<Map<String, Object>>> productServiceFallback() {
        log.warn("Circuit open — product-service fallback triggered");
        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(fallbackBody("product-service", "Product catalog is temporarily unavailable.")));
    }

    @GetMapping("/default")
    public Mono<ResponseEntity<Map<String, Object>>> defaultFallback() {
        log.warn("Circuit open — default fallback triggered");
        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(fallbackBody("unknown", "Service is temporarily unavailable. Please try again later.")));
    }

    private Map<String, Object> fallbackBody(String service, String message) {
        return Map.of(
                "status",    "error",
                "service",   service,
                "message",   message,
                "timestamp", Instant.now().toString(),
                "retryAfter", "30s"
        );
    }
}
