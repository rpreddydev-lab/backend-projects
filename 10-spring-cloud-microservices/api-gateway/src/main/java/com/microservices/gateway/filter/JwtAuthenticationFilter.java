package com.microservices.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Global JWT Authentication Filter.
 *
 * <p>Runs before ALL routes. Validates the {@code Authorization: Bearer <token>} header.
 * On success, extracts subject and roles from JWT claims and forwards them as headers
 * to downstream services so they don't need to re-validate.
 *
 * <p><strong>Spring Cloud Gateway filter chain:</strong>
 * <pre>
 *   Client → [JwtAuthFilter (order=1)] → [RateLimiter] → [CB filter] → Service
 * </pre>
 *
 * <p>Public endpoints (/actuator/health, /fallback/**) are whitelisted and skip auth.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final List<String> PUBLIC_PATHS = List.of(
        "/actuator", "/fallback", "/api/auth"
    );

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Override
    public int getOrder() {
        return 1; // Run before rate limiter and circuit breaker filters
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Whitelist public endpoints
        if (PUBLIC_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Missing or invalid Authorization header for path: {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        try {
            Claims claims = validateToken(token);
            String subject = claims.getSubject();
            String roles   = claims.get("roles", String.class);

            log.debug("Authenticated user: {} roles: {} path: {}", subject, roles, path);

            // Forward user identity to downstream services as headers
            ServerWebExchange mutated = exchange.mutate()
                .request(r -> r
                    .header("X-Auth-User-Id", subject)
                    .header("X-Auth-User-Roles", roles != null ? roles : ""))
                .build();

            return chain.filter(mutated);

        } catch (JwtException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    private Claims validateToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.parser()
                   .verifyWith(key)
                   .build()
                   .parseSignedClaims(token)
                   .getPayload();
    }
}
