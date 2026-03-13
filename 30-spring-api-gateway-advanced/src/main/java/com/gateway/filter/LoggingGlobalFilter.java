package com.gateway.filter;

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

import java.time.Instant;

/**
 * LoggingGlobalFilter — applied to every route.
 *
 * Logs:
 *   - Incoming: method, URI, headers (sanitized), remote address
 *   - Outgoing: status code, duration
 *
 * Order: Ordered.HIGHEST_PRECEDENCE + 100 so it runs before JWT but after
 * the correlation ID filter (HIGHEST_PRECEDENCE + 10).
 */
@Component
public class LoggingGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(LoggingGlobalFilter.class);
    private static final String START_TIME_ATTR = "gateway.start.time";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        exchange.getAttributes().put(START_TIME_ATTR, Instant.now().toEpochMilli());

        log.info("[GATEWAY-IN]  correlationId={} method={} uri={} remoteAddr={}",
                exchange.getRequest().getHeaders().getFirst("X-Correlation-ID"),
                request.getMethod(),
                request.getURI(),
                request.getRemoteAddress());

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            ServerHttpResponse response = exchange.getResponse();
            Long startTime = exchange.getAttribute(START_TIME_ATTR);
            long duration = startTime != null ? Instant.now().toEpochMilli() - startTime : -1;

            log.info("[GATEWAY-OUT] correlationId={} status={} durationMs={}",
                    exchange.getRequest().getHeaders().getFirst("X-Correlation-ID"),
                    response.getStatusCode(),
                    duration);
        }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
