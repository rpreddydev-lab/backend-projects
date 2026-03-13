# 24 — Spring Resilience Masterclass

## What Is This Project?

A **complete Resilience4j reference** for Spring Boot 3 that demonstrates all five
core resilience patterns — CircuitBreaker, Retry, RateLimiter, Bulkhead (Semaphore
and ThreadPool), and TimeLimiter — with annotation-driven configuration, fallback
methods, and Actuator health endpoints.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "The external inventory service is down — how do I stop cascading failures?" | `@CircuitBreaker` — after 50% failure rate, circuit OPENS and all calls immediately invoke the fallback |
| "The payment API is flaky — how do I retry with backoff?" | `@Retry` with exponential backoff — 4 attempts: 500ms → 1s → 2s → fallback |
| "Users are flooding the orders endpoint — how do I limit requests?" | `@RateLimiter` — 5 calls per 10-second window; excess calls immediately invoke fallback |
| "Many concurrent threads hammering the inventory service will exhaust my thread pool" | `@Bulkhead` — Semaphore type limits to 3 concurrent calls; ThreadPool type uses a dedicated bounded pool |
| "A slow report query is blocking the HTTP thread indefinitely" | `@TimeLimiter` — cancel the `CompletableFuture` after 1 second |
| "How do I observe circuit breaker state in production?" | `management.endpoints.exposure.include: circuitbreakers` — `/actuator/health` shows CLOSED/OPEN/HALF_OPEN per CB |

---

## How Is It Implemented?

```
HTTP Request
│
▼
Controller
│
▼
Service method with Resilience4j annotation
│
├─ @CircuitBreaker(name="productService", fallbackMethod="inventoryFallback")
│   CLOSED → OPEN (after 50% failures in last 5 calls)
│   OPEN → HALF_OPEN (after 10s)
│   HALF_OPEN → CLOSED/OPEN (based on 3 probe calls)
│
├─ @Retry(name="paymentService", fallbackMethod="chargeFallback")
│   Attempt 1 → wait 500ms → Attempt 2 → wait 1s → Attempt 3 → wait 2s → fallback
│
├─ @RateLimiter(name="orderService", fallbackMethod="createOrderFallback")
│   5 calls/10s window; 6th call → RequestNotPermitted → fallback immediately
│
├─ @Bulkhead(name="inventoryService")         [Semaphore — max 3 concurrent]
│   @Bulkhead(type=THREADPOOL, ...)           [ThreadPool — core=2, max=4, queue=2]
│
└─ @TimeLimiter(name="reportService")         [cancel CompletableFuture after 1s]
   Must return CompletableFuture<T>
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [CircuitBreaker](#1-circuitbreaker)
   - [Retry](#2-retry)
   - [RateLimiter](#3-ratelimiter)
   - [Bulkhead — Semaphore](#4-bulkhead--semaphore)
   - [Bulkhead — ThreadPool](#5-bulkhead--threadpool)
   - [TimeLimiter](#6-timelimiter)
   - [Composing Patterns](#7-composing-patterns)
   - [Actuator Integration](#8-actuator-integration)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `resilience4j-spring-boot3` | Auto-configuration + annotations for all 5 patterns |
| `resilience4j-micrometer` | Export CB state transitions as Micrometer metrics |
| `spring-boot-starter-aop` | Required for annotation-driven decoration |
| Micrometer + Prometheus | `resilience4j.circuitbreaker.*`, `retry.*`, `ratelimiter.*` metrics |

---

## Project Structure

```
24-spring-resilience-masterclass/
└── src/main/java/com/resilience/
    ├── client/
    │   └── ExternalPaymentClient.java  # Simulates unreliable external service
    ├── controller/
    │   ├── ProductController.java      # CircuitBreaker demo
    │   ├── PaymentController.java      # Retry demo
    │   ├── OrderController.java        # RateLimiter demo
    │   ├── InventoryController.java    # Bulkhead demo
    │   └── ReportController.java       # TimeLimiter demo
    └── service/
        ├── ProductService.java         # @CircuitBreaker
        ├── PaymentService.java         # @Retry
        ├── OrderService.java           # @RateLimiter
        ├── InventoryService.java       # @Bulkhead (Semaphore + ThreadPool)
        └── ReportService.java          # @TimeLimiter
```

---

## Core Concepts

### 1. CircuitBreaker

The circuit breaker pattern prevents cascading failures. It monitors call outcomes
and "trips" (opens) when the failure rate exceeds a threshold:

```java
@Service
public class ProductService {

    @CircuitBreaker(name = "productService", fallbackMethod = "inventoryFallback")
    public String checkInventory(Long productId) {
        // This call is wrapped by the circuit breaker
        return paymentClient.checkInventory(String.valueOf(productId));
    }

    // Fallback: called when OPEN or on failure
    // Signature must match the primary method + Throwable parameter
    public String inventoryFallback(Long productId, Throwable ex) {
        log.warn("CircuitBreaker OPEN — using fallback. Cause: {}", ex.getMessage());
        return productRepository.findById(productId)
            .map(p -> "FALLBACK: local stock = " + p.getStock())
            .orElse("FALLBACK: product not found locally");
    }
}
```

**State transitions:**
```
CLOSED ──(50% failures in 5 calls)──▶ OPEN
  ▲                                      │
  │                                   (10s wait)
  │                                      │
  └──(3 probe calls succeed)──── HALF_OPEN
```

**Configuration:**
```yaml
resilience4j:
  circuitbreaker:
    instances:
      productService:
        slidingWindowType: COUNT_BASED
        slidingWindowSize: 5               # evaluate last 5 calls
        failureRateThreshold: 50           # open if ≥50% fail
        slowCallDurationThreshold: 2s      # calls >2s are counted as failures
        slowCallRateThreshold: 50          # open if ≥50% of calls are slow
        waitDurationInOpenState: 10s       # stay OPEN for 10 seconds
        permittedNumberOfCallsInHalfOpenState: 3
        automaticTransitionFromOpenToHalfOpenEnabled: true
        recordExceptions:
          - com.resilience.exception.ExternalServiceException
```

---

### 2. Retry

```java
@Service
public class PaymentService {

    @Retry(name = "paymentService", fallbackMethod = "chargeFallback")
    public String charge(String orderId, double amount) {
        log.info("Attempting charge for order '{}' amount={}", orderId, amount);
        return paymentClient.charge(orderId, amount);
    }

    // Fallback when all retry attempts are exhausted
    public String chargeFallback(String orderId, double amount, Throwable ex) {
        log.error("All retry attempts exhausted for order '{}'. Cause: {}", orderId, ex.getMessage());
        return "RETRY_EXHAUSTED: order " + orderId + " queued for manual processing";
    }
}
```

**Configuration — exponential backoff:**
```yaml
resilience4j:
  retry:
    instances:
      paymentService:
        maxAttempts: 4                     # 1 original + 3 retries
        waitDuration: 500ms                # first wait
        enableExponentialBackoff: true
        exponentialBackoffMultiplier: 2    # 500ms → 1000ms → 2000ms
        retryExceptions:
          - com.resilience.exception.ExternalServiceException
        ignoreExceptions:
          - com.resilience.exception.ResourceNotFoundException  # don't retry 404s
```

**Retry timeline:**
```
Attempt 1 → ExternalServiceException → wait 500ms
Attempt 2 → ExternalServiceException → wait 1000ms
Attempt 3 → ExternalServiceException → wait 2000ms
Attempt 4 → ExternalServiceException → chargeFallback()
```

---

### 3. RateLimiter

Limits calls per time window — useful to prevent API flooding or meet
downstream rate quotas:

```java
@Service
public class OrderService {

    @RateLimiter(name = "orderService", fallbackMethod = "createOrderFallback")
    public Order createOrder(String productName, Integer quantity, BigDecimal totalAmount) {
        Order order = new Order(productName, quantity, totalAmount);
        order.setStatus(Order.OrderStatus.CONFIRMED);
        return orderRepository.save(order);
    }

    public Order createOrderFallback(String productName, Integer quantity,
                                      BigDecimal totalAmount, Throwable ex) {
        log.warn("Rate limit exceeded — order queued. Cause: {}", ex.getMessage());
        Order order = new Order(productName, quantity, totalAmount);
        order.setStatus(Order.OrderStatus.RATE_LIMITED);
        return orderRepository.save(order);  // save for later processing
    }
}
```

**Configuration:**
```yaml
resilience4j:
  ratelimiter:
    instances:
      orderService:
        limitForPeriod: 5        # 5 calls allowed
        limitRefreshPeriod: 10s  # window resets every 10 seconds
        timeoutDuration: 0       # fail immediately when limit exceeded (no waiting)
```

When the 6th call arrives within the 10-second window, `RequestNotPermitted` is
thrown immediately and the fallback runs.

---

### 4. Bulkhead — Semaphore

Limits concurrent calls via a semaphore. Excess concurrent calls immediately
invoke the fallback:

```java
@Service
public class InventoryService {

    @Bulkhead(name = "inventoryService", fallbackMethod = "inventoryFallback")
    public String checkStock(String productId) {
        // Max 3 concurrent executions allowed
        Thread.sleep(200);  // simulate work
        return paymentClient.checkInventory(productId);
    }

    public String inventoryFallback(String productId, Throwable ex) {
        log.warn("Bulkhead full — using cached data. Cause: {}", ex.getMessage());
        return "BULKHEAD_FALLBACK: cached stock for product " + productId;
    }
}
```

**Configuration:**
```yaml
resilience4j:
  bulkhead:
    instances:
      inventoryService:
        maxConcurrentCalls: 3    # max 3 simultaneous calls
        maxWaitDuration: 0       # don't wait for a permit — fail immediately
```

---

### 5. Bulkhead — ThreadPool

Executes calls on a dedicated bounded thread pool — isolates the thread pool from
the rest of the application. **Must return `CompletableFuture`:**

```java
@Bulkhead(name = "inventoryServiceTP",
          type = Bulkhead.Type.THREADPOOL,
          fallbackMethod = "reserveFallback")
public CompletableFuture<String> reserveStock(String productId, int qty) {
    return CompletableFuture.supplyAsync(() -> {
        Thread.sleep(300);
        return "RESERVED: " + qty + " units of " + productId;
    });
}

public CompletableFuture<String> reserveFallback(String productId, int qty, Throwable ex) {
    return CompletableFuture.completedFuture(
        "QUEUED: reservation for " + qty + " x " + productId + " will be processed later");
}
```

**Configuration:**
```yaml
resilience4j:
  thread-pool-bulkhead:
    instances:
      inventoryServiceTP:
        coreThreadPoolSize: 2
        maxThreadPoolSize: 4
        queueCapacity: 2         # 4 + 2 = 6 max before BulkheadFullException
        keepAliveDuration: 20ms
```

---

### 6. TimeLimiter

Cancels a `CompletableFuture` if it doesn't complete within the timeout duration.
**Must return `CompletableFuture`:**

```java
@Service
public class ReportService {

    @TimeLimiter(name = "reportService", fallbackMethod = "reportFallback")
    @CircuitBreaker(name = "reportServiceCB")
    public CompletableFuture<String> generateReport(String reportType) {
        return CompletableFuture.supplyAsync(() -> {
            log.info("Generating {} report...", reportType);
            Thread.sleep(3000);  // simulates slow query — longer than 1s timeout
            return "REPORT: " + reportType + " completed";
        });
    }

    public CompletableFuture<String> reportFallback(String reportType, Throwable ex) {
        log.warn("Report generation timed out for type '{}'. Cause: {}", reportType, ex.getMessage());
        return CompletableFuture.completedFuture(
            "TIMEOUT_FALLBACK: " + reportType + " report queued for async generation");
    }
}
```

**Configuration:**
```yaml
resilience4j:
  timelimiter:
    instances:
      reportService:
        timeoutDuration: 1s          # cancel if not done in 1 second
        cancelRunningFuture: true    # interrupt the running thread
```

---

### 7. Composing Patterns

Multiple patterns can be stacked on the same method. The application order is
(inside-out): `TimeLimiter` → `CircuitBreaker` → `Retry` → `RateLimiter` → `Bulkhead`.

```java
@TimeLimiter(name = "reportService", fallbackMethod = "reportFallback")
@CircuitBreaker(name = "reportServiceCB")
public CompletableFuture<String> generateReport(String reportType) { ... }
```

Stacking rationale:
1. **TimeLimiter** wraps outermost — cancels the whole operation if too slow
2. **CircuitBreaker** wraps the timed call — trips on repeated timeouts
3. They share the fallback (TimeLimiter fallback must match CircuitBreaker's)

---

### 8. Actuator Integration

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health, metrics, prometheus, circuitbreakers, ratelimiters, retries
  endpoint:
    health:
      show-details: always
  health:
    circuitbreakers:
      enabled: true
    ratelimiters:
      enabled: true
```

**Check circuit breaker states:**
```bash
curl http://localhost:8080/actuator/health | jq '.components.circuitBreakers'
```

**Sample health response:**
```json
{
  "productService": {
    "status": "UP",
    "details": {
      "state": "CLOSED",
      "failureRate": "20.0%",
      "bufferedCalls": 5,
      "failedCalls": 1
    }
  }
}
```

**Prometheus metrics:**
```
resilience4j_circuitbreaker_state{name="productService"} 0  # 0=CLOSED, 1=OPEN, 2=HALF_OPEN
resilience4j_retry_calls_total{name="paymentService",kind="successful_without_retry"}
resilience4j_ratelimiter_available_permissions{name="orderService"}
resilience4j_bulkhead_available_concurrent_calls{name="inventoryService"}
```

---

## REST API Reference

**Base URL:** `http://localhost:8080`

### CircuitBreaker Demo (ProductService)
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/products/{id}/inventory` | Check inventory (wrapped in CB) |
| `GET` | `/api/products/{id}/inventory/force-fail` | Force failure to trip the CB |

### Retry Demo (PaymentService)
| Method | Path | Description |
|---|---|---|
| `POST` | `/api/payments/charge` | Charge with retry + fallback |
| `POST` | `/api/payments/charge-no-fallback` | Charge with retry, exception propagates |

### RateLimiter Demo (OrderService)
| Method | Path | Description |
|---|---|---|
| `POST` | `/api/orders` | Create order (5 per 10s) |
| `GET` | `/api/orders/{id}` | Get order (rate-limited read) |

### Bulkhead Demo (InventoryService)
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/inventory/{productId}/check` | Semaphore bulkhead (max 3 concurrent) |
| `POST` | `/api/inventory/{productId}/reserve` | ThreadPool bulkhead (returns 202) |

### TimeLimiter Demo (ReportService)
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/reports/{type}` | Generate report (1s timeout) |

---

## Running the Application

```bash
cd 24-spring-resilience-masterclass
./mvnw spring-boot:run
```

**Try the circuit breaker:**
```bash
# Trip the circuit breaker by sending 5 failing requests
for i in {1..6}; do
  curl -s "http://localhost:8080/api/products/999/inventory" && echo
done
# After 3+ failures, responses switch to the fallback instantly
```

**Try the rate limiter:**
```bash
# Send 7 requests quickly — 6th and 7th should be rate-limited
for i in {1..7}; do
  curl -s -X POST "http://localhost:8080/api/orders" \
    -H "Content-Type: application/json" \
    -d '{"productName":"Widget","quantity":1,"totalAmount":9.99}'
done
```

---

## Configuration Reference

```yaml
resilience4j:
  circuitbreaker:
    instances:
      productService:
        slidingWindowSize: 5
        failureRateThreshold: 50       # % of failures to open circuit
        waitDurationInOpenState: 10s
        permittedNumberOfCallsInHalfOpenState: 3

  retry:
    instances:
      paymentService:
        maxAttempts: 4
        waitDuration: 500ms
        enableExponentialBackoff: true
        exponentialBackoffMultiplier: 2

  ratelimiter:
    instances:
      orderService:
        limitForPeriod: 5
        limitRefreshPeriod: 10s
        timeoutDuration: 0

  bulkhead:
    instances:
      inventoryService:
        maxConcurrentCalls: 3
        maxWaitDuration: 0

  thread-pool-bulkhead:
    instances:
      inventoryServiceTP:
        coreThreadPoolSize: 2
        maxThreadPoolSize: 4
        queueCapacity: 2

  timelimiter:
    instances:
      reportService:
        timeoutDuration: 1s
        cancelRunningFuture: true
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| CircuitBreaker states | `ProductService.java` | CLOSED → OPEN (on failure threshold) → HALF_OPEN (after wait) → CLOSED/OPEN (on probe calls) |
| Fallback method signature | All service files | Must match primary method parameters + `Throwable` at the end; return type must match |
| Sliding window types | `application.yml` | `COUNT_BASED` evaluates last N calls; `TIME_BASED` evaluates calls in last N seconds |
| Slow call detection | `application.yml` | `slowCallDurationThreshold: 2s` — slow calls count as failures for CB trip threshold |
| Retry `ignoreExceptions` | `application.yml` | `ResourceNotFoundException` (404) is not retried — prevents retry storms on permanent errors |
| Exponential backoff | `application.yml` | `enableExponentialBackoff: true` + `multiplier: 2` — avoids thundering herd on recovery |
| Semaphore vs ThreadPool Bulkhead | `InventoryService.java` | Semaphore: limits concurrent calls in caller's thread; ThreadPool: executes in dedicated pool + returns `CompletableFuture` |
| TimeLimiter + CompletableFuture | `ReportService.java` | TimeLimiter only works with `CompletableFuture` — it cannot cancel synchronous blocking calls |
| Composing annotations | `ReportService.java` | Stack order (outer to inner): Retry → CB → RateLimiter → Bulkhead → TimeLimiter |
| Actuator circuit breaker | `application.yml` | `management.health.circuitbreakers.enabled: true` — expose state in `/actuator/health` |
