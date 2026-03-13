package com.microservices.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Global logging filter — logs every request/response through the gateway.
 *
 * <p>Adds a {@code X-Correlation-Id} header to every request so the same ID
 * appears in logs across all downstream services, enabling end-to-end tracing
 * without relying on Zipkin.
 *
 * <p>This runs before the JWT filter (order = -1) so correlation ID is
 * always present even for rejected unauthenticated requests.
 */
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    @Override
    public int getOrder() {
        return -1; // Runs first
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // Re-use existing correlation ID (set by client or upstream proxy) or generate one
        String correlationId = request.getHeaders().getFirst(CORRELATION_ID_HEADER);
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
        }

        final String finalCorrelationId = correlationId;
        long startTime = System.currentTimeMillis();

        log.info("[{}] --> {} {}",
            finalCorrelationId, request.getMethod(), request.getURI());

        ServerWebExchange mutated = exchange.mutate()
            .request(r -> r.header(CORRELATION_ID_HEADER, finalCorrelationId))
            .build();

        return chain.filter(mutated)
            .then(Mono.fromRunnable(() -> {
                ServerHttpResponse response = mutated.getResponse();
                long duration = System.currentTimeMillis() - startTime;
                log.info("[{}] <-- {} {} {}ms",
                    finalCorrelationId,
                    response.getStatusCode(),
                    request.getURI(),
                    duration);
            }));
    }
}
