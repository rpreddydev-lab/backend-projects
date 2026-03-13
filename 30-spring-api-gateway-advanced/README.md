# 30 — Spring API Gateway Advanced

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A production-ready Spring Cloud Gateway implementation featuring JWT authentication, correlation IDs, circuit breakers, retry, rate limiting with Redis, custom global filters, request/response transformation, and programmatic route definitions. |
| **Why does it matter?** | An API gateway is the single entry point for a microservices system — it handles cross-cutting concerns (auth, observability, routing, resilience) so downstream services don't have to. |
| **Core framework** | Spring Cloud Gateway (reactive, non-blocking on Netty), Resilience4j, Redis |
| **Port** | `8102` |
| **Key dependencies** | `spring-cloud-starter-gateway`, `spring-cloud-starter-circuitbreaker-reactor-resilience4j`, `spring-boot-starter-data-redis-reactive`, JJWT |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Route Configuration — YAML](#route-configuration--yaml)
4. [Programmatic Routes — Java DSL](#programmatic-routes--java-dsl)
5. [Global Filters](#global-filters)
6. [JWT Authentication Filter](#jwt-authentication-filter)
7. [Correlation ID Filter](#correlation-id-filter)
8. [Logging Global Filter](#logging-global-filter)
9. [Custom Gateway Filter Factories](#custom-gateway-filter-factories)
10. [Circuit Breaker Integration](#circuit-breaker-integration)
11. [Retry Configuration](#retry-configuration)
12. [Rate Limiting with Redis](#rate-limiting-with-redis)
13. [Fallback Controller](#fallback-controller)
14. [CORS Configuration](#cors-configuration)
15. [Actuator & Observability](#actuator--observability)
16. [Running the Project](#running-the-project)
17. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
                         External Clients
                              │
                              ▼
                   ┌──────────────────────┐
                   │   API Gateway :8102  │
                   │   (Spring WebFlux)   │
                   └──────────┬───────────┘
                              │
              ┌───────────────▼────────────────┐
              │         Global Filter Chain     │
              │                                 │
              │  [1] CorrelationIdFilter        │  ← highest priority
              │  [2] LoggingGlobalFilter        │  ← request/response log
              │  [3] JwtAuthenticationFilter    │  ← JWT validation
              └───────────────┬────────────────┘
                              │
              ┌───────────────▼────────────────┐
              │         Route Matching          │
              │                                 │
              │  Predicates: Path, Header, etc. │
              │                                 │
              │  /api/v1/users/**   → user-svc  │
              │  /api/v1/orders/**  → order-svc │
              │  /api/v1/products/**→ product-svc│
              │  /auth/**           → auth-svc   │
              │  /public/**         → public-svc │
              └───────────────┬────────────────┘
                              │
              ┌───────────────▼────────────────┐
              │       Route-Level Filters       │
              │                                 │
              │  StripPrefix    (path rewrite)  │
              │  AddRequestHeader               │
              │  CircuitBreaker (Resilience4j)  │
              │  Retry          (backoff)        │
              │  RequestRateLimiter (Redis)      │
              └───────────────┬────────────────┘
                              │
                   ┌──────────▼───────────┐
                   │  Load Balancer (lb://)│
                   └──────────┬───────────┘
                              │
              ┌───────────────┼───────────────┐
              ▼               ▼               ▼
       user-service    order-service   product-service
```

---

## Project Structure

```
src/main/java/com/gateway/
├── config/
│   ├── GatewayRoutesConfig.java     # Programmatic Java DSL routes
│   ├── CircuitBreakerConfiguration.java
│   ├── CorsConfig.java
│   └── JwtProperties.java
├── filter/
│   ├── JwtAuthenticationFilter.java       # GlobalFilter — JWT auth
│   ├── CorrelationIdFilter.java            # GlobalFilter — X-Correlation-ID
│   ├── LoggingGlobalFilter.java            # GlobalFilter — request logging
│   ├── RequestTransformationGatewayFilterFactory.java   # Custom filter factory
│   └── ResponseTransformationGatewayFilterFactory.java
├── fallback/
│   └── FallbackController.java
└── health/
    └── GatewayHealthIndicator.java
```

---

## Route Configuration — YAML

```yaml
spring:
  cloud:
    gateway:
      default-filters:
        - DedupeResponseHeader=Access-Control-Allow-Credentials Access-Control-Allow-Origin
        - ResponseTransformation=X-Served-By, api-gateway   # custom factory

      routes:
        - id: user-service
          uri: lb://user-service          # load-balanced service discovery
          predicates:
            - Path=/api/v1/users/**
          filters:
            - StripPrefix=2               # /api/v1/users/123 → /users/123
            - AddRequestHeader=X-Internal-Source, gateway
            - RequestTransformation=X-Service-Id, user-service
            - name: CircuitBreaker
              args:
                name: user-service-cb
                fallbackUri: forward:/fallback/user-service
            - name: Retry
              args:
                retries: 3
                statuses: BAD_GATEWAY, SERVICE_UNAVAILABLE, GATEWAY_TIMEOUT
                methods: GET
                backoff:
                  firstBackoff: 50ms
                  maxBackoff: 500ms
                  factor: 2

        - id: product-service
          uri: lb://product-service
          predicates:
            - Path=/api/v1/products/**
          filters:
            - RewritePath=/api/v1/products/(?<segment>.*), /products/${segment}
```

### Built-in Filter Reference

| Filter | Example | Purpose |
|--------|---------|---------|
| `StripPrefix` | `StripPrefix=2` | Remove first 2 path segments |
| `AddRequestHeader` | `AddRequestHeader=X-Source, gw` | Add header to upstream request |
| `AddResponseHeader` | `AddResponseHeader=X-Powered-By, GW` | Add header to client response |
| `RewritePath` | `RewritePath=/api/v1/(.*), /$1` | Regex path rewrite |
| `CircuitBreaker` | `name: CircuitBreaker` | Resilience4j circuit breaker |
| `Retry` | `name: Retry, retries: 3` | Retry on failure |
| `RequestRateLimiter` | `name: RequestRateLimiter` | Token-bucket rate limiting |
| `DedupeResponseHeader` | Dedupe CORS headers | Remove duplicate response headers |

---

## Programmatic Routes — Java DSL

```java
@Bean
public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
    return builder.routes()

        // Route 1: API v2 with service-version header
        .route("user-service-v2", r -> r
            .path("/api/v2/users/**")
            .filters(f -> f
                .stripPrefix(2)
                .addRequestHeader("X-Service-Version", "v2")
                .addRequestHeader("X-Internal-Token", "gateway-internal")
                .addResponseHeader("X-Powered-By", "Spring-Cloud-Gateway")
            )
            .uri("lb://user-service"))

        // Route 2: 301 redirect
        .route("legacy-redirect", r -> r
            .path("/redirect/old-api/**")
            .filters(f -> f.redirect(301, "/api/v1/"))
            .uri("no://op"))   // URI irrelevant — redirect doesn't proxy

        // Route 3: Admin route — requires X-Admin header predicate
        .route("admin-service", r -> r
            .path("/api/admin/**")
            .and()
            .header("X-Admin", "true")   // AND predicate — both must match
            .filters(f -> f
                .stripPrefix(2)
                .addRequestHeader("X-Internal-Source", "gateway-admin")
            )
            .uri("lb://admin-service"))

        .build();
}
```

---

## Global Filters

Global filters apply to **every** request regardless of route. They form the first layer of the filter chain.

```
GlobalFilter execution order (lower number = higher priority):
  [HIGHEST_PRECEDENCE + 10] CorrelationIdFilter
  [HIGHEST_PRECEDENCE + 20] LoggingGlobalFilter
  [HIGHEST_PRECEDENCE + 30] JwtAuthenticationFilter
```

---

## JWT Authentication Filter

```java
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    // Public paths that skip JWT validation
    private static final List<String> PUBLIC_PATHS = List.of(
        "/auth/", "/actuator/", "/fallback/", "/public/"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Skip JWT for public paths
        if (PUBLIC_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(7);
        try {
            Key signingKey = Keys.hmacShaKeyFor(
                jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));

            Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();

            // Forward claims as headers to downstream services
            ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header("X-User-Id", claims.getSubject())
                .header("X-User-Role", (String) claims.get("role"))
                .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (ExpiredJwtException e) {
            return unauthorized(exchange, "Token expired");
        } catch (SignatureException | MalformedJwtException e) {
            return unauthorized(exchange, "Invalid token");
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return response.setComplete();
    }
}
```

### JWT Flow

```
Client → Gateway
  Authorization: Bearer eyJhbGc...
         │
         ▼
  JwtAuthenticationFilter
    ├── Parse JWT (HMAC-SHA256)
    ├── Validate signature & expiry
    ├── Extract subject (userId) and "role" claim
    └── Forward as headers:
          X-User-Id: user123
          X-User-Role: ADMIN
         │
         ▼
  Downstream microservice
    (reads X-User-Id / X-User-Role — no JWT parsing needed!)
```

---

## Correlation ID Filter

```java
@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_HEADER = "X-Correlation-ID";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Preserve client-provided ID or generate a new UUID
        String correlationId = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        final String finalId = correlationId;

        // Mutate request to add the correlation header
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
            .header(CORRELATION_HEADER, finalId)
            .build();

        ServerWebExchange mutatedExchange = exchange.mutate()
            .request(mutatedRequest)
            .build();

        // Also add to response so client can correlate
        mutatedExchange.getResponse().beforeCommit(() -> {
            mutatedExchange.getResponse().getHeaders().set(CORRELATION_HEADER, finalId);
            return Mono.empty();
        });

        return chain.filter(mutatedExchange);
    }

    @Override
    public int getOrder() { return Ordered.HIGHEST_PRECEDENCE + 10; }
}
```

The `X-Correlation-ID` flows through **every service** in the chain, enabling end-to-end log tracing across microservices.

---

## Logging Global Filter

```java
@Component
public class LoggingGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        long startTime = System.currentTimeMillis();

        log.info("[GATEWAY] → {} {} from {} correlationId={}",
            request.getMethod(), request.getURI().getPath(),
            request.getRemoteAddress(),
            request.getHeaders().getFirst("X-Correlation-ID"));

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            long duration = System.currentTimeMillis() - startTime;
            log.info("[GATEWAY] ← {} {} {}ms",
                exchange.getResponse().getStatusCode(),
                request.getURI().getPath(), duration);
        }));
    }
}
```

> **Reactive pattern:** `chain.filter(exchange).then(...)` — the `.then()` runs after the downstream response is received, enabling response logging and timing.

---

## Custom Gateway Filter Factories

### RequestTransformationGatewayFilterFactory

```java
// Applied as: RequestTransformation=X-Service-Id, user-service
public class RequestTransformationGatewayFilterFactory
    extends AbstractNameValueGatewayFilterFactory {

    @Override
    public GatewayFilter apply(NameValueConfig config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest().mutate()
                .header(config.getName(), config.getValue())   // add header
                .header("X-Gateway-Timestamp", String.valueOf(System.currentTimeMillis()))
                .build();
            return chain.filter(exchange.mutate().request(request).build());
        };
    }
}
```

Custom filter factories extend `AbstractNameValueGatewayFilterFactory` for simple key-value configuration, or `AbstractGatewayFilterFactory<Config>` for more complex configs.

---

## Circuit Breaker Integration

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: user-service
          filters:
            - name: CircuitBreaker
              args:
                name: user-service-cb
                fallbackUri: forward:/fallback/user-service

resilience4j:
  circuitbreaker:
    configs:
      default:
        sliding-window-size: 10
        failure-rate-threshold: 60      # Open after 60% failures
        wait-duration-in-open-state: 30s
    instances:
      user-service-cb:
        base-config: default
        failure-rate-threshold: 50      # Stricter for user service
        wait-duration-in-open-state: 20s
  timelimiter:
    instances:
      user-service-cb:
        timeout-duration: 5s           # 5s timeout for user service calls
```

### Fallback Controller

```java
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/{service}")
    public ResponseEntity<Map<String, Object>> fallback(
            @PathVariable String service,
            ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
            "status", 503,
            "error", "Service Unavailable",
            "message", service + " is temporarily unavailable. Please try again later.",
            "timestamp", LocalDateTime.now().toString(),
            "correlationId", exchange.getRequest().getHeaders().getFirst("X-Correlation-ID")
        ));
    }
}
```

---

## Retry Configuration

```yaml
filters:
  - name: Retry
    args:
      retries: 3
      statuses: BAD_GATEWAY, SERVICE_UNAVAILABLE, GATEWAY_TIMEOUT
      methods: GET        # Only retry idempotent methods
      backoff:
        firstBackoff: 50ms
        maxBackoff: 500ms
        factor: 2         # Exponential: 50ms → 100ms → 200ms → ... → 500ms
        basedOnPreviousValue: false
```

> **Only retry GET.** Retrying POST/PUT could cause duplicate operations (create order twice). Only retry idempotent methods.

---

## Rate Limiting with Redis

```yaml
# In route filters:
- name: RequestRateLimiter
  args:
    redis-rate-limiter.replenishRate: 10     # 10 requests/second
    redis-rate-limiter.burstCapacity: 20     # burst up to 20
    redis-rate-limiter.requestedTokens: 1
    key-resolver: "#{@userKeyResolver}"      # custom key: per user

spring:
  data:
    redis:
      host: localhost
      port: 6379
```

```java
@Bean
public KeyResolver userKeyResolver() {
    // Rate limit per authenticated user (from JWT header)
    return exchange -> {
        String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
        return Mono.just(userId != null ? userId : "anonymous");
    };
}
```

### Token Bucket Algorithm

```
replenishRate = 10  →  10 tokens added per second
burstCapacity  = 20 →  max tokens in bucket

Normal traffic:  1 req → 1 token consumed. OK up to 10 req/s
Burst:           20 rapid requests → use all 20 tokens. Then rate-limited.
Recovery:        10 tokens replenished each second.
Rate limited:    HTTP 429 Too Many Requests
```

---

## CORS Configuration

```yaml
spring:
  cloud:
    gateway:
      globalcors:
        corsConfigurations:
          '[/**]':
            allowedOrigins: "*"
            allowedMethods: "*"
            allowedHeaders: "*"
            exposedHeaders: "X-Correlation-ID, X-Gateway-Version"
      default-filters:
        # Prevent duplicate CORS headers from upstream services
        - DedupeResponseHeader=Access-Control-Allow-Credentials Access-Control-Allow-Origin
```

> **`DedupeResponseHeader`:** Upstream services may also set CORS headers. Without deduplication, both gateway and service headers appear — browsers reject duplicate CORS headers. `DedupeResponseHeader` keeps only the first value.

---

## Actuator & Observability

The Gateway exposes a `/actuator/gateway` endpoint for runtime introspection:

```bash
# List all registered routes
curl http://localhost:8102/actuator/gateway/routes

# Get globalfilters
curl http://localhost:8102/actuator/gateway/globalfilters

# Get route filters
curl http://localhost:8102/actuator/gateway/routefilters

# Health
curl http://localhost:8102/actuator/health
```

---

## Running the Project

```bash
# Start Redis (rate limiter backend)
docker run -d -p 6379:6379 redis:7-alpine

# Run gateway
cd /Users/raygapu/purushotham/projects/30-spring-api-gateway-advanced
./mvnw spring-boot:run
```

Application starts on port **8102**. Downstream services are expected at load-balancer URIs `lb://user-service` etc. (register them with Spring Cloud Discovery, or override with static URIs for testing).

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **Reactive gateway** | Spring Cloud Gateway uses WebFlux (Netty, non-blocking) — handles thousands of concurrent connections with a small thread pool |
| **`GlobalFilter` vs `GatewayFilter`** | `GlobalFilter` applies to every route; `GatewayFilter` applies to specific routes |
| **`Ordered` interface** | Controls filter execution order — lower number = higher priority |
| **Request mutation** | WebFlux requests are immutable; use `.mutate().header(...).build()` to add headers |
| **`beforeCommit`** | Register code to run before the response is flushed — used to add response headers after downstream returns |
| **`lb://` URI scheme** | Triggers Spring Cloud LoadBalancer — resolves service instances from discovery (Eureka, Consul) or static configuration |
| **`StripPrefix=2`** | Removes first 2 path segments: `/api/v1/users/123` → `/users/123`. Gateway handles versioning, downstream stays clean |
| **`RewritePath`** | Regex-based path rewriting — flexible alternative to StripPrefix |
| **Circuit breaker in gateway** | Gateway-level CB protects all downstream services — circuit opens after threshold failures, fallback is served immediately |
| **Retry only GET** | POST/PUT may cause duplicate state changes — only retry idempotent methods |
| **Redis rate limiting** | Token-bucket algorithm with configurable replenish rate and burst capacity — Redis stores state for distributed gateway instances |
| **JWT extraction** | Gateway validates the token once, extracts claims into headers (`X-User-Id`, `X-User-Role`) — downstream services trust the gateway |
| **Correlation ID** | UUID propagated across ALL services — enables distributed tracing without a tracing framework |
| **`DedupeResponseHeader`** | Prevents duplicate CORS headers when both gateway and upstream set them |
