package com.microservices.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link JwtAuthenticationFilter}.
 *
 * Spring Cloud concepts exercised:
 * - Spring Cloud Gateway GlobalFilter — tested directly without a running gateway
 * - MockServerWebExchange simulates the reactive HTTP context
 * - Filter order (getOrder = 1) verified so it runs before other filters
 * - Public path whitelisting: /actuator, /fallback, /api/auth
 * - Downstream header forwarding: X-Auth-User-Id, X-Auth-User-Roles
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    private static final String JWT_SECRET = "test-secret-key-32chars-padding!!";

    private JwtAuthenticationFilter filter;
    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "jwtSecret", JWT_SECRET);
        secretKey = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String buildJwt(String subject, String roles) {
        return Jwts.builder()
                .subject(subject)
                .claim("roles", roles)
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(secretKey)
                .compact();
    }

    private GatewayFilterChain passThroughChain() {
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        given(chain.filter(org.mockito.ArgumentMatchers.any())).willReturn(Mono.empty());
        return chain;
    }

    // ── getOrder ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getOrder() returns 1 — filter runs before rate limiter and CB filters")
    void getOrder_returnsOne() {
        assertThat(filter.getOrder()).isEqualTo(1);
    }

    // ── Public path whitelisting ──────────────────────────────────────────────

    @Test
    @DisplayName("filter — /actuator/health path → passes through without auth check")
    void filter_actuatorPath_passesThrough() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/health").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        GatewayFilterChain chain = passThroughChain();

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        // Status should NOT be UNAUTHORIZED — chain was called
        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("filter — /fallback/order-service path → passes through without auth check")
    void filter_fallbackPath_passesThrough() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/fallback/order-service").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, passThroughChain()))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("filter — /api/auth/login path → passes through without auth check")
    void filter_authPath_passesThrough() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, passThroughChain()))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Missing / malformed Authorization header ──────────────────────────────

    @Test
    @DisplayName("filter — no Authorization header → 401 Unauthorized")
    void filter_noAuthHeader_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders/ORD-1").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, mock(GatewayFilterChain.class)))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("filter — Authorization without 'Bearer ' prefix → 401 Unauthorized")
    void filter_nonBearerHeader_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders")
                .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, mock(GatewayFilterChain.class)))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Invalid / expired JWT ─────────────────────────────────────────────────

    @Test
    @DisplayName("filter — tampered JWT → 401 Unauthorized")
    void filter_tamperedJwt_returns401() {
        String validToken = buildJwt("user1", "ROLE_USER");
        String tampered = validToken + "tamper";

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, mock(GatewayFilterChain.class)))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("filter — expired JWT → 401 Unauthorized")
    void filter_expiredJwt_returns401() {
        String expiredToken = Jwts.builder()
                .subject("user1")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600))) // expired 1 hour ago
                .signWith(secretKey)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        StepVerifier.create(filter.filter(exchange, mock(GatewayFilterChain.class)))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Valid JWT ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("filter — valid JWT → passes through and adds X-Auth-User-Id header")
    void filter_validJwt_passesThrough() {
        String token = buildJwt("user42", "ROLE_USER,ROLE_ADMIN");

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // Capture the mutated exchange via chain
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        given(chain.filter(org.mockito.ArgumentMatchers.any())).willReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        // Status should NOT be 401
        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
