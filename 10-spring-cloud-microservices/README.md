# 10 — Spring Cloud Microservices

## What Is This Project?

A production-grade **Spring Cloud microservices system** built around an e-commerce order fulfilment scenario. Six independent Spring Boot services communicate through an API Gateway, discover each other via Eureka, load their configuration from a central Config Server, call each other with resilience via OpenFeign + Resilience4j, emit domain events over Kafka, and share distributed traces through Zipkin.

The system is designed to illustrate every major Spring Cloud component working together as they would in a real production deployment.

---

## Why Does It Exist?

Building a single service is easy. Building a system of services that is observable, resilient, and maintainable requires understanding a set of tools that most tutorials treat in isolation.

| Common Problem | Solution Shown Here |
|---|---|
| Service A needs Service B's URL — hardcoded config | Eureka service registry + Spring Cloud LoadBalancer — services find each other by name |
| Config spread across 6 `application.yml` files | Spring Cloud Config Server — one git-backed repo drives all service configs |
| If Inventory Service is down, Order Service crashes | Resilience4j Circuit Breaker + Feign FallbackFactory — safe defaults on failure |
| Temporary errors (network blip) cause permanent order failures | Resilience4j `@Retry` on Feign client — automatic retry with backoff |
| Cross-service call chain is invisible | Micrometer Tracing + Zipkin — distributed traces show full request path |
| Authentication checked in every service separately | JWT filter at the API Gateway — token validated once; user ID forwarded as header |
| Notification service needs to know about orders without tight coupling | Kafka event streaming — Order Service publishes event; Notification Service subscribes |
| Can't run all services locally without coordination | Docker Compose with ordered health-check `depends_on` |

---

## How Is It Implemented?

```
                          ┌─────────────────────────────────────┐
                          │  Spring Cloud Config Server  :8888  │
                          │  (serves config to all services)     │
                          └────────────────┬────────────────────┘
                                           │ fetches config
                 ┌─────────────────────────▼────────────────────────────┐
                 │      Eureka Server (Service Registry)  :8761          │
                 │      All services register here                       │
                 └───────────┬────────────────┬──────────────────────────┘
                             │ discovers       │ discovers
     Client                  ▼                ▼
      │       ┌──────────────────────────────────────────────────────┐
      └──────►│  API Gateway  :8080                                  │
              │  - JWT auth filter (validates Bearer token)           │
              │  - Rate limiter (per-user, Redis-backed)              │
              │  - Circuit breaker filter → /fallback/** routes       │
              │  - Routes: /api/orders/** → order-service             │
              │            /api/inventory/** → inventory-service       │
              └───────────────┬────────────────────────────────────────┘
                              │ routes via LoadBalancer
          ┌───────────────────┴────────────────────────────┐
          │                                                 │
          ▼                                                 ▼
  ┌──────────────────┐                        ┌──────────────────────┐
  │  Order Service   │ ──Feign+CB+Retry──────►│  Inventory Service   │
  │  :8081           │                        │  :8082               │
  │  - place order   │◄── InventoryResponse ──│  - check stock       │
  │  - get orders    │                        │  - reserve stock     │
  └──────┬───────────┘                        └──────────────────────┘
         │ StreamBridge
         │ publishes OrderPlaced event
         ▼
     Kafka Topic: order-events
         │
         └──────────────────────────────────────┐
                                                ▼
                                   ┌──────────────────────────┐
                                   │  Notification Service    │
                                   │  :8083                   │
                                   │  - consumes OrderEvent   │
                                   │  - sends email/mock      │
                                   └──────────────────────────┘

     All services → Zipkin  :9411  (distributed tracing)
     All services → Prometheus :9090 / Grafana :3000
```

---

## Table of Contents

- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Services Overview](#services-overview)
- [Core Concepts](#core-concepts)
  - [1. Config Server — Centralised Configuration](#1-config-server--centralised-configuration)
  - [2. Eureka — Service Discovery](#2-eureka--service-discovery)
  - [3. API Gateway — Routing and Filtering](#3-api-gateway--routing-and-filtering)
  - [4. JWT Authentication Filter](#4-jwt-authentication-filter)
  - [5. Rate Limiting at the Gateway](#5-rate-limiting-at-the-gateway)
  - [6. Circuit Breaker at the Gateway](#6-circuit-breaker-at-the-gateway)
  - [7. OpenFeign — Declarative REST Client](#7-openfeign--declarative-rest-client)
  - [8. Resilience4j Circuit Breaker](#8-resilience4j-circuit-breaker)
  - [9. Feign FallbackFactory — Graceful Degradation](#9-feign-fallbackfactory--graceful-degradation)
  - [10. Spring Cloud Stream — Event Publishing](#10-spring-cloud-stream--event-publishing)
  - [11. Notification Service — Event Consumer](#11-notification-service--event-consumer)
  - [12. Micrometer Tracing — Distributed Tracing](#12-micrometer-tracing--distributed-tracing)
  - [13. Custom Metrics](#13-custom-metrics)
- [REST API Reference](#rest-api-reference)
- [Running the Full Stack](#running-the-full-stack)
- [Running Tests](#running-tests)
- [Configuration Reference](#configuration-reference)
- [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| Spring Boot 3.2.3 | Service foundation |
| Spring Cloud 2023.x | Cloud integration umbrella |
| Spring Cloud Config Server | Centralised external configuration |
| Spring Cloud Netflix Eureka | Service registry and discovery |
| Spring Cloud Gateway | Reactive API gateway |
| Spring Cloud LoadBalancer | Client-side load balancing |
| OpenFeign | Declarative HTTP client between services |
| Resilience4j | Circuit Breaker, Retry, Bulkhead, RateLimiter |
| Spring Cloud Stream + Kafka | Event-driven messaging |
| Micrometer Tracing + Zipkin | Distributed tracing |
| Micrometer + Prometheus | Metrics |
| Redis | Gateway rate-limiter backend |
| PostgreSQL | Persistent storage per service |
| Docker Compose | Full local stack orchestration |

---

## Project Structure

```
10-spring-cloud-microservices/
├── docker-compose.yml                         # Full stack: kafka, postgres, redis, zipkin, all services
├── pom.xml                                    # Parent POM — dependency management for all modules
│
├── config-server/                             # Spring Cloud Config Server (port 8888)
│   └── src/main/
│       ├── ConfigServerApplication.java       # @EnableConfigServer
│       └── resources/
│           ├── application.yml                # git URI or classpath config source
│           └── config/                        # Config files served to services
│               ├── order-service.yml
│               ├── inventory-service.yml
│               ├── notification-service.yml
│               └── api-gateway.yml
│
├── eureka-server/                             # Eureka Service Registry (port 8761)
│   └── src/main/
│       ├── EurekaServerApplication.java       # @EnableEurekaServer
│       ├── config/EurekaSecurityConfig.java   # Basic auth for Eureka dashboard
│       └── resources/application.yml
│
├── api-gateway/                               # Spring Cloud Gateway (port 8080)
│   └── src/main/
│       ├── ApiGatewayApplication.java
│       ├── config/GatewayConfig.java          # KeyResolver, fallback routes
│       ├── filter/JwtAuthenticationFilter.java # GlobalFilter: JWT validation
│       └── filter/RequestLoggingFilter.java   # GlobalFilter: request/response logging
│
├── order-service/                             # Order domain (port 8081)
│   └── src/main/
│       ├── client/InventoryClient.java        # @FeignClient with CB + Retry
│       ├── client/InventoryClientFallbackFactory.java  # Safe defaults on failure
│       ├── service/OrderService.java          # Places orders: Feign + StreamBridge + Metrics
│       ├── controller/OrderController.java    # REST endpoints
│       ├── model/Order.java, OrderStatus.java
│       └── event/OrderEvent.java              # Kafka event payload
│
├── inventory-service/                         # Inventory domain (port 8082)
│   └── src/main/
│       ├── controller/InventoryController.java
│       ├── service/InventoryService.java
│       └── model/InventoryItem.java
│
└── notification-service/                      # Event consumer (port 8083)
    └── src/main/
        ├── consumer/OrderEventConsumer.java   # @KafkaListener
        ├── service/NotificationService.java
        └── event/OrderEvent.java
```

---

## Services Overview

| Service | Port | Key responsibility |
|---|---|---|
| `config-server` | 8888 | Serves `application.yml` for all services from git/classpath |
| `eureka-server` | 8761 | Service registry — all services register and discover here |
| `api-gateway` | 8080 | Entry point — JWT auth, rate limiting, routing, circuit breaking |
| `order-service` | 8081 | Place + query orders; calls inventory via Feign; publishes Kafka events |
| `inventory-service` | 8082 | Check + reserve stock; source of truth for product availability |
| `notification-service` | 8083 | Consumes `order-events` topic; sends notifications |

**Infrastructure:**

| Service | Port | Purpose |
|---|---|---|
| Kafka + Zookeeper | 9092 | Event streaming backbone |
| PostgreSQL (order) | 5433 | Order service database |
| PostgreSQL (inventory) | 5434 | Inventory service database |
| Redis | 6379 | Gateway rate limiter |
| Zipkin | 9411 | Distributed trace collector + UI |
| Prometheus | 9090 | Metrics scraping |
| Grafana | 3000 | Metrics dashboards |

---

## Core Concepts

### 1. Config Server — Centralised Configuration

Instead of each service carrying its own full `application.yml`, the Config Server is the single source of truth:

```yaml
# config-server: application.yml
spring:
  cloud:
    config:
      server:
        git:
          uri: https://github.com/your-org/config-repo
          default-label: main
        # Or use classpath for local dev:
        # native:
        #   search-locations: classpath:/config
```

Services pull their config on startup:
```yaml
# order-service: bootstrap.yml
spring:
  application:
    name: order-service
  config:
    import: "configserver:http://config-server:8888"
```

The Config Server returns `order-service.yml` from the git repo. Properties from the Config Server override the service's own `application.yml`. No restart of Config Server needed to change service config — services poll for updates or you push a `/actuator/refresh`.

---

### 2. Eureka — Service Discovery

Every service registers with Eureka on startup:
```yaml
# order-service: application.yml
eureka:
  client:
    service-url:
      defaultZone: http://eureka-server:8761/eureka/
    register-with-eureka: true
    fetch-registry: true
  instance:
    prefer-ip-address: true
    lease-renewal-interval-in-seconds: 10  # heartbeat frequency
```

When `order-service` calls `inventory-service` via Feign, the `@FeignClient(name="inventory-service")` is resolved through the Eureka registry + Spring Cloud LoadBalancer — no hard-coded hostnames or ports.

Dashboard: `http://localhost:8761`

---

### 3. API Gateway — Routing and Filtering

Routes are defined in `application.yml`:

```yaml
# api-gateway: application.yml
spring:
  cloud:
    gateway:
      routes:
        - id: order-service
          uri: lb://order-service     # lb:// = LoadBalancer (Eureka-backed)
          predicates:
            - Path=/api/orders/**
          filters:
            - name: CircuitBreaker
              args:
                name: order-service
                fallbackUri: forward:/fallback/orders
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 10
                redis-rate-limiter.burstCapacity: 20
                key-resolver: "#{@userKeyResolver}"

        - id: inventory-service
          uri: lb://inventory-service
          predicates:
            - Path=/api/inventory/**
          filters:
            - name: CircuitBreaker
              args:
                name: inventory-service
                fallbackUri: forward:/fallback/inventory
```

`lb://order-service` tells the gateway to use the LoadBalancer to resolve `order-service` from Eureka — zero hardcoded URLs.

---

### 4. JWT Authentication Filter

A `GlobalFilter` (runs on every request before routing):

```java
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    @Override
    public int getOrder() { return 1; } // before rate limiter (order 2) and CB (order 3)

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Public paths skip auth
        if (PUBLIC_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        try {
            String token = authHeader.substring(7);
            Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();

            // Forward user info as headers to downstream services
            ServerWebExchange mutated = exchange.mutate()
                .request(exchange.getRequest().mutate()
                    .header("X-Auth-User-Id", claims.getSubject())
                    .header("X-Auth-User-Roles", claims.get("roles", String.class))
                    .build())
                .build();
            return chain.filter(mutated);

        } catch (JwtException e) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }
}
```

Downstream services read `X-Auth-User-Id` and `X-Auth-User-Roles` — they never re-validate the JWT.

---

### 5. Rate Limiting at the Gateway

Redis-backed token bucket rate limiter, per authenticated user:

```java
// GatewayConfig.java
@Bean
public KeyResolver userKeyResolver() {
    return exchange -> {
        String userId = exchange.getRequest().getHeaders().getFirst("X-Auth-User-Id");
        return userId != null
            ? Mono.just(userId)
            : Mono.just(exchange.getRequest().getRemoteAddress()
                .getAddress().getHostAddress());
    };
}
```

Rate limits are per-user (from JWT header), not per-IP — correct for multi-user applications.

---

### 6. Circuit Breaker at the Gateway

When `order-service` returns 5xx or times out repeatedly, the gateway circuit opens and routes to the fallback:

```java
// GatewayConfig.java
@Bean
public RouterFunction<ServerResponse> fallbackRoutes() {
    return RouterFunctions.route()
        .GET("/fallback/orders", req ->
            ServerResponse.status(503)
                .bodyValue(Map.of(
                    "status", 503,
                    "message", "order-service is currently unavailable. Please retry."
                )))
        .POST("/fallback/orders", req ->
            ServerResponse.status(503)
                .bodyValue(Map.of("message", "order-service unavailable")))
        .build();
}
```

Clients receive a structured JSON error instead of a raw 503.

---

### 7. OpenFeign — Declarative REST Client

Interface + annotations → Feign generates the HTTP client:

```java
// InventoryClient.java
@FeignClient(
    name = "inventory-service",                      // resolved via Eureka
    fallbackFactory = InventoryClientFallbackFactory.class
)
public interface InventoryClient {

    @CircuitBreaker(name = "inventory-service")
    @Retry(name = "inventory-service")
    @GetMapping("/inventory/{productCode}/check")
    InventoryResponse checkAvailability(
        @PathVariable("productCode") String productCode,
        @RequestParam("quantity") int quantity
    );

    @CircuitBreaker(name = "inventory-service")
    @PutMapping("/inventory/{productCode}/reserve")
    InventoryResponse reserveStock(@PathVariable String productCode, @RequestParam int quantity);
}
```

Usage:
```java
// Zero boilerplate — Feign handles serialization, LoadBalancer, CB, Retry, trace propagation
InventoryResponse inventory = inventoryClient.checkAvailability(
    request.getProductCode(), request.getQuantity());
```

---

### 8. Resilience4j Circuit Breaker

```yaml
resilience4j:
  circuitbreaker:
    instances:
      inventory-service:
        slidingWindowSize: 10
        failureRateThreshold: 50           # open if ≥50% of last 10 calls fail
        waitDurationInOpenState: 10s
        permittedNumberOfCallsInHalfOpenState: 3
  retry:
    instances:
      inventory-service:
        maxAttempts: 3
        waitDuration: 500ms
        enableExponentialBackoff: true
        exponentialBackoffMultiplier: 2    # 500ms → 1000ms → 2000ms
```

**States:** `CLOSED` → (50% failure) → `OPEN` → (wait 10s) → `HALF-OPEN` → (3 test calls pass) → `CLOSED`

---

### 9. Feign FallbackFactory — Graceful Degradation

`FallbackFactory` gives access to the root cause exception:

```java
@Component
public class InventoryClientFallbackFactory implements FallbackFactory<InventoryClient> {

    @Override
    public InventoryClient create(Throwable cause) {
        // cause is: CallNotPermittedException (CB open), TimeoutException, FeignException (HTTP error)
        log.warn("Inventory service fallback: {}", cause.getMessage());

        return new InventoryClient() {
            @Override
            public InventoryResponse checkAvailability(String productCode, int quantity) {
                return InventoryResponse.unavailable(productCode,
                    "Inventory service temporarily unavailable");
            }

            @Override
            public InventoryResponse reserveStock(String productCode, int quantity) {
                return InventoryResponse.unavailable(productCode,
                    "Inventory service temporarily unavailable");
            }
        };
    }
}
```

The fallback prevents cascade failure — order-service rejects orders gracefully when inventory-service is down.

---

### 10. Spring Cloud Stream — Event Publishing

`OrderService` publishes events without coupling to Kafka:

```java
// OrderService.java
private final StreamBridge streamBridge;

@Transactional
public OrderDto.Response createOrder(OrderDto.CreateRequest request) {
    // ... validate inventory, persist order ...

    OrderEvent event = new OrderEvent(
        order.getId(), order.getCustomerId(),
        order.getProductCode(), order.getQuantity(), "ORDER_PLACED");

    streamBridge.send("order-events", MessageBuilder.withPayload(event)
        .setHeader("eventType", "ORDER_PLACED")
        .build());

    return OrderDto.Response.from(order);
}
```

If you switch from Kafka to RabbitMQ, only the binding config changes — `OrderService` is unaffected.

---

### 11. Notification Service — Event Consumer

```java
// OrderEventConsumer.java
@KafkaListener(topics = "order-events", groupId = "notification-service")
public void consumeOrderEvent(OrderEvent event) {
    switch (event.getEventType()) {
        case "ORDER_PLACED"    -> notificationService.sendOrderConfirmation(event);
        case "ORDER_CANCELLED" -> notificationService.sendOrderCancellation(event);
        default -> log.warn("Unknown event type: {}", event.getEventType());
    }
}
```

Notification service is completely decoupled — it never calls order-service API. New event types or consumers can be added without changing order-service.

---

### 12. Micrometer Tracing — Distributed Tracing

`@Observed` creates a custom span:
```java
@Observed(name = "order.create", contextualName = "createOrder")
public OrderDto.Response createOrder(OrderDto.CreateRequest request) { ... }
```

Feign propagates the trace context (W3C `traceparent`) to inventory-service automatically. In Zipkin (`http://localhost:9411`) you see the full trace:

```
Gateway [traceId=abc123]
  └── Order Service → createOrder [spanId=def456]
        └── Feign → inventory-service → checkAvailability [spanId=ghi789]
```

`management.tracing.sampling.probability: 1.0` — captures 100% of traces (use 0.1 in production).

---

### 13. Custom Metrics

```java
// OrderService.java
this.ordersCreatedCounter = Counter.builder("orders.created")
        .description("Total orders successfully placed")
        .register(meterRegistry);

// Incremented on success:
ordersCreatedCounter.increment();
// Incremented on failure:
ordersFailedCounter.increment();
```

Appears in Prometheus scrape at `/actuator/prometheus` and graphable in Grafana.

---

## REST API Reference

All requests go through API Gateway at `:8080`. Include `Authorization: Bearer <token>`.

### Orders (`/api/orders`)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/orders` | Place a new order |
| `GET` | `/api/orders/{id}` | Get order by ID |
| `GET` | `/api/orders/customer/{customerId}` | Get orders for a customer |
| `PATCH` | `/api/orders/{id}/cancel` | Cancel an order |

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"customerId":"cust-123","productCode":"SKU-001","quantity":2,"unitPrice":999.99}'
```

### Inventory (`/api/inventory`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/inventory/{productCode}/check?quantity=N` | Check if N units in stock |
| `GET` | `/api/inventory/{productCode}` | Get inventory details |
| `PUT` | `/api/inventory/{productCode}/reserve?quantity=N` | Reserve N units |
| `PUT` | `/api/inventory/{productCode}/restock?quantity=N` | Add N units |

### Monitoring

| URL | Description |
|---|---|
| `http://localhost:8761` | Eureka dashboard |
| `http://localhost:9411` | Zipkin distributed traces |
| `http://localhost:9090` | Prometheus |
| `http://localhost:3000` | Grafana (admin/admin) |

---

## Running the Full Stack

```bash
cd 10-spring-cloud-microservices
docker compose up -d

# Check all services are healthy
docker compose ps

# Stream logs
docker compose logs -f order-service
```

**Startup order** (enforced by `depends_on: condition: service_healthy`):
1. `zookeeper`, databases, `redis`, `zipkin`
2. `kafka`
3. `config-server`
4. `eureka-server`
5. All application services

```bash
# Stop (keep DB data)
docker compose down

# Stop + remove all volumes
docker compose down -v
```

---

## Running Tests

```bash
# All modules
mvn test

# Single module
cd order-service && mvn test
cd api-gateway && mvn test
```

| Module | Test strategy |
|---|---|
| `order-service` | Mockito (mocks Feign + StreamBridge), @WebMvcTest, @SpringBootTest with H2 |
| `inventory-service` | Mockito unit, @WebMvcTest |
| `api-gateway` | Unit test filter logic |
| `notification-service` | Unit test consumer logic |

---

## Configuration Reference

```yaml
# order-service (served by Config Server)
resilience4j:
  circuitbreaker:
    instances:
      inventory-service:
        slidingWindowSize: 10
        failureRateThreshold: 50
        waitDurationInOpenState: 10s
  retry:
    instances:
      inventory-service:
        maxAttempts: 3
        waitDuration: 500ms

management:
  tracing:
    sampling:
      probability: 1.0
  zipkin:
    tracing:
      endpoint: http://zipkin:9411/api/v2/spans
```

---

## Key Learning Points

| Concept | Where to look | The insight |
|---|---|---|
| Config Server bootstrap | All `bootstrap.yml` files | `spring.config.import=configserver:...` — fetches config before context starts |
| Eureka service name resolution | `InventoryClient.java` | `@FeignClient(name="inventory-service")` — Eureka resolves the name, no URLs |
| `FallbackFactory` vs `Fallback` | `InventoryClientFallbackFactory.java` | Factory gives root cause exception — critical for logging CB vs timeout vs HTTP error |
| Circuit breaker states | Config Server config | CLOSED → OPEN → HALF-OPEN — always set `waitDurationInOpenState` |
| Gateway GlobalFilter ordering | `JwtAuthenticationFilter.java` | `getOrder()` — JWT auth must run first (order 1), before rate limiter (order 2) |
| JWT forwarded as headers | `JwtAuthenticationFilter.java` | Gateway validates once → `X-Auth-User-Id` header — downstream services trust it |
| `StreamBridge` decoupling | `OrderService.java` | Business code sends to channel name — binding maps to Kafka topic |
| Trace propagation via Feign | Automatic | Feign adds W3C `traceparent` to outbound calls — spans auto-linked in Zipkin |
| `@Observed` custom spans | `OrderService.java` | Adds named span — visible in Zipkin alongside auto-generated spans |
| Rate limiting key | `GatewayConfig.java` | Per-user limit (from JWT) is correct; per-IP breaks for shared NAT |
| `lb://` in Gateway routes | `api-gateway: application.yml` | Triggers Spring Cloud LoadBalancer → Eureka registry lookup |
