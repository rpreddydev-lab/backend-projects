package com.microservices.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Gateway configuration beans.
 *
 * <p>Provides:
 * <ul>
 *   <li>{@code userKeyResolver} — extracts rate-limiter key from JWT header
 *       (set by {@link com.microservices.gateway.filter.JwtAuthenticationFilter}).
 *       Falls back to client IP for unauthenticated requests.</li>
 *   <li>Fallback routes — static JSON responses served when circuit breaker opens.</li>
 * </ul>
 */
@Configuration
public class GatewayConfig {

    /**
     * Rate limiter key resolver.
     *
     * <p>Uses the {@code X-Auth-User-Id} header injected by the JWT filter.
     * This means rate limits are per-authenticated-user, not per-IP,
     * which is the correct production behaviour.
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst("X-Auth-User-Id");
            if (userId != null) {
                return Mono.just(userId);
            }
            // Unauthenticated: rate-limit by IP
            String ip = exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : "unknown";
            return Mono.just(ip);
        };
    }

    /**
     * Fallback routes — served when a circuit breaker opens.
     *
     * <p>Returns a JSON body explaining the service is temporarily unavailable
     * rather than a raw 503 or empty response.
     */
    @Bean
    public RouterFunction<ServerResponse> fallbackRoutes() {
        return RouterFunctions.route()
            .GET("/fallback/orders", req ->
                ServiceUnavailableResponse("order-service"))
            .GET("/fallback/inventory", req ->
                ServiceUnavailableResponse("inventory-service"))
            .GET("/fallback/notifications", req ->
                ServiceUnavailableResponse("notification-service"))
            .POST("/fallback/orders", req ->
                ServiceUnavailableResponse("order-service"))
            .build();
    }

    private static Mono<ServerResponse> ServiceUnavailableResponse(String service) {
        return ServerResponse.status(503)
            .bodyValue(Map.of(
                "status", 503,
                "error", "Service Temporarily Unavailable",
                "message", service + " is currently unavailable. Please retry in a few seconds.",
                "service", service
            ));
    }
}
