# 12 — Spring Observability Masterclass

## What Is This Project?

A **production-grade observability reference** built on Spring Boot 3.2 that demonstrates the
**three pillars of observability** — Metrics, Traces, and Logs — using the modern Spring Boot 3
stack.

The application is an Order Management Service instrumented end-to-end so you can see exactly
what happens inside the service at every level:

- **Metrics** — Micrometer counters, timers, gauges, distribution summaries → Prometheus → Grafana
- **Traces** — `@Observed` + Micrometer Tracing with Brave bridge → Zipkin for distributed trace visualization
- **Logs** — structured JSON logging (Logstash encoder) + Loki log aggregation → Grafana

---

## Why Does It Exist?

| Common Problem | Solution Shown Here |
|---|---|
| "I can't tell if my app is healthy" | Custom `HealthIndicator` reports business-level health (queue depth, stuck orders) |
| "I don't know how long my methods take" | `@Observed` auto-creates a span + timer for any annotated method |
| "I want HTTP endpoint latency percentiles" | `@Timed` on the controller class; p50/p95/p99 from `publishPercentiles` |
| "I need to see how revenue is distributed" | `DistributionSummary` for order amounts with percentiles |
| "Logs are hard to search across services" | Structured JSON via Logstash encoder + Loki push appender; query in Grafana |
| "I can't correlate logs with traces" | `traceId` and `spanId` injected into MDC → appear in every log line |
| "My Gauge is always stale" | Gauge pulls live from a `repository.count()` call on each scrape — no staleness |
| "I want all actuator endpoints exposed" | `management.endpoints.web.exposure.include=*` + health details always shown |

---

## How Is It Implemented?

```
HTTP Request
     │
     ▼  @Timed (records HTTP latency as Micrometer Timer)
┌────────────────┐
│ OrderController│
└───────┬────────┘
        │  @Observed (creates Micrometer Observation = span + timer)
        ▼
┌────────────────┐
│  OrderService  │──► OrderMetrics (Counter, Timer, DistributionSummary)
└───────┬────────┘
        │
        ▼
┌────────────────┐
│  OrderRepository│ ◄── Gauge reads count live on each Prometheus scrape
└────────────────┘

Metrics pipeline:
  /actuator/prometheus ──► Prometheus (scrape every 15s) ──► Grafana dashboards

Traces pipeline:
  Brave tracer ──► Zipkin reporter ──► Zipkin UI (trace waterfall)
  traceId/spanId ──► SLF4J MDC ──► log lines

Logs pipeline:
  Logback ──► Loki4j appender ──► Loki ──► Grafana (LogQL queries)
  JSON format: {"timestamp":"...","traceId":"...","spanId":"...","message":"..."}

Health:
  /actuator/health/orderQueue ──► custom HealthIndicator (DOWN if stuck orders)
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [Micrometer Counter](#1-micrometer-counter)
   - [Micrometer Timer](#2-micrometer-timer)
   - [Micrometer Gauge](#3-micrometer-gauge)
   - [DistributionSummary](#4-distributionsummary)
   - [@Observed — Auto-instrumentation](#5-observed--auto-instrumentation)
   - [@Timed on Controller](#6-timed-on-controller)
   - [Custom HealthIndicator](#7-custom-healthindicator)
   - [Micrometer Tracing + Brave](#8-micrometer-tracing--brave)
   - [Trace Context in Logs (MDC)](#9-trace-context-in-logs-mdc)
   - [Structured JSON Logging](#10-structured-json-logging)
   - [Loki Log Aggregation](#11-loki-log-aggregation)
   - [Prometheus + Grafana Setup](#12-prometheus--grafana-setup)
4. [REST API Reference](#rest-api-reference)
5. [Actuator Endpoints](#actuator-endpoints)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Configuration Reference](#configuration-reference)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| Spring Boot | 3.2.3 | Application framework |
| Spring Boot Actuator | 3.2.3 | Exposes health, metrics, info endpoints |
| Micrometer Core | 3.2.3 | Metrics abstraction (counters, timers, gauges) |
| micrometer-registry-prometheus | 3.2.3 | Exports metrics in Prometheus format at `/actuator/prometheus` |
| micrometer-tracing-bridge-brave | 3.2.3 | Connects Micrometer Observation API to Brave tracer |
| zipkin-reporter-brave | 3.x | Sends completed spans to Zipkin over HTTP |
| logstash-logback-encoder | 7.4 | Encodes log events as structured JSON |
| loki-logback-appender (Loki4j) | 1.4.2 | Pushes log batches to Loki via HTTP |
| Spring Data JPA | 3.2.3 | Order persistence |
| H2 / PostgreSQL | — | In-memory (dev) / production DB |
| Testcontainers | 1.19.6 | Integration tests with real PostgreSQL |
| Java | 21 | LTS runtime |

---

## Project Structure

```
12-spring-observability-masterclass/
└── src/
    ├── main/java/com/observability/
    │   ├── SpringObservabilityApplication.java   # @EnableAspectJAutoProxy (needed for @Observed AOP)
    │   ├── controller/
    │   │   ├── OrderController.java              # @Timed on class → all endpoints measured
    │   │   └── GlobalExceptionHandler.java       # @RestControllerAdvice; 404/400/500 mapping
    │   ├── service/
    │   │   └── OrderService.java                 # @Observed on create/process → auto span + timer
    │   ├── metrics/
    │   │   └── OrderMetrics.java                 # Counter, Timer, Gauge, DistributionSummary
    │   ├── health/
    │   │   └── OrderQueueHealthIndicator.java    # Business health: stuck orders → DOWN
    │   ├── entity/
    │   │   └── Order.java                        # JPA entity; Status enum: PENDING/PROCESSING/COMPLETED/CANCELLED
    │   └── repository/
    │       └── OrderRepository.java              # JpaRepository + countByStatus, sumCompletedAmount
    ├── main/resources/
    │   ├── application.yml                       # Port 8093, H2, tracing probability 1.0
    │   └── logback-spring.xml                    # JSON encoder + Loki4j appender
    └── test/
        ├── config/                               # @ActiveProfiles("test") overrides
        ├── metrics/OrderMetricsTest.java         # Verifies counter/timer increments
        ├── health/OrderQueueHealthIndicatorTest.java  # Tests UP/DOWN/OUT_OF_SERVICE states
        └── integration/ObservabilityIntegrationTest.java  # Full lifecycle with MockMvc
```

---

## Core Concepts

### 1. Micrometer Counter

A **Counter** measures a monotonically increasing value. Use it for totals you never reset.

```java
// Registration — do this once in the constructor
this.ordersCreatedCounter = Counter.builder("orders.created.total")
        .description("Total number of orders created")
        .tag("app", "observability-masterclass")   // label for Prometheus filtering
        .register(registry);

// Increment — call each time the event happens
public void recordOrderCreated(double amount) {
    ordersCreatedCounter.increment();
    // also record the amount in a DistributionSummary
}
```

**Prometheus output:**
```
orders_created_total{app="observability-masterclass"} 42.0
```

**Grafana query:**
```promql
rate(orders_created_total[5m])   # new orders per second over last 5 minutes
```

**Naming convention:** Use `.` in Java code, Prometheus converts to `_`.
`orders.created.total` → `orders_created_total`.

---

### 2. Micrometer Timer

A **Timer** measures both the **count** and **total duration** of events. You get:
- `.count` — number of calls
- `.sum` — total time
- `.max` — maximum observed duration
- Percentiles (p50, p95, p99) if configured

```java
this.orderProcessingTimer = Timer.builder("orders.processing.duration")
        .description("Time taken to process an order")
        .tag("app", "observability-masterclass")
        .publishPercentiles(0.5, 0.95, 0.99)   // computed in-process (no histogram)
        .register(registry);

// Usage pattern 1: wrap a Runnable
public void recordProcessingTime(Runnable processing) {
    orderProcessingTimer.record(processing);
}

// Usage pattern 2: Timer.Sample for try/finally accuracy
public Timer.Sample startTimer() {
    return Timer.start();   // records start time against a clock
}
public void stopTimer(Timer.Sample sample) {
    sample.stop(orderProcessingTimer);   // records elapsed duration
}
```

**`publishPercentiles` vs `publishPercentileHistogram`:**
- `publishPercentiles(0.95)` — computes p95 locally in the JVM (no server-side aggregation)
- `publishPercentileHistogram(true)` — sends histogram buckets to Prometheus; enables
  `histogram_quantile()` across multiple instances — use this in production with multi-pod deployments

---

### 3. Micrometer Gauge

A **Gauge** reports a **point-in-time value** by reading from a source function on every scrape.
Unlike a Counter, it can go up or down.

```java
// Gauge backed by a repository query — called on EVERY Prometheus scrape
Gauge.builder("orders.pending.count",
              orderRepository,                           // the "state object"
              repo -> repo.countByStatus(Order.Status.PENDING))  // function applied to it
     .description("Current number of pending orders")
     .register(registry);

// Revenue gauge
Gauge.builder("orders.completed.revenue", orderRepository,
              OrderRepository::sumCompletedAmount)
     .description("Total revenue from completed orders")
     .baseUnit("dollars")
     .register(registry);
```

**Why pass the repository as a weak reference:**
Micrometer holds the state object as a **weak reference** to avoid memory leaks. If you pass a
lambda capturing a local variable, the lambda may be GC'd unexpectedly. Always pass a stable
object (Spring bean) and a method reference.

**Alerting example:**
```promql
# Alert if pending orders exceed 1000
orders_pending_count > 1000
```

---

### 4. DistributionSummary

A **DistributionSummary** records the distribution of values (not time). Use it for
monetary amounts, payload sizes, queue depths.

```java
this.orderAmountSummary = DistributionSummary.builder("orders.amount")
        .description("Distribution of order amounts in USD")
        .baseUnit("dollars")
        .publishPercentiles(0.5, 0.95)   // p50 and p95 order amount
        .register(registry);

public void recordOrderCreated(double amount) {
    ordersCreatedCounter.increment();
    orderAmountSummary.record(amount);   // record the $ amount
}
```

**Prometheus output:**
```
orders_amount_dollars_count 42.0
orders_amount_dollars_sum 3149.58
orders_amount_dollars_0_5 49.99    # p50 order amount
orders_amount_dollars_0_95 199.0   # p95 order amount
```

**Timer vs DistributionSummary:**
- `Timer` — for durations (nanoseconds internally)
- `DistributionSummary` — for any other numeric distribution (dollars, bytes, items)

---

### 5. `@Observed` — Auto-instrumentation

`@Observed` (Micrometer Observation API) **automatically creates a span and timer** for the
annotated method — no boilerplate needed:

```java
@Service
@Transactional(readOnly = true)
public class OrderService {

    @Transactional
    @Observed(
        name = "order.create",                          // metric name
        contextualName = "creating-order",              // span display name in Zipkin
        lowCardinalityKeyValues = {"operation", "create"}  // tags on the span/metric
    )
    public Order create(String product, Integer quantity, Double amount, String customerId) {
        // Micrometer creates:
        //   1. A Micrometer Timer: order.create (with tag operation=create)
        //   2. A Brave span: "creating-order" visible in Zipkin
        Order order = orderRepository.save(new Order(product, quantity, amount, customerId));
        orderMetrics.recordOrderCreated(amount);
        return order;
    }

    @Transactional
    @Observed(name = "order.process", contextualName = "processing-order")
    public Order process(Long id) { ... }
}
```

**Requirements for `@Observed` to work:**
1. `micrometer-tracing-bridge-brave` on classpath → enables `ObservationRegistry`
2. `@EnableAspectJAutoProxy` on the application class (or auto-configured via Spring Boot)
3. `ObservationAspect` bean — provided automatically by Spring Boot Actuator autoconfiguration

**What you get for free:**
- Timer in Prometheus: `order_create_seconds_count`, `order_create_seconds_sum`, `order_create_seconds_max`
- Span in Zipkin with tags: `operation=create`
- Errors automatically recorded as `error=true` tag + exception detail in span

---

### 6. `@Timed` on Controller

`@Timed` at the class level **measures every endpoint** in that controller:

```java
@RestController
@RequestMapping("/api/orders")
@Timed(value = "http.orders", description = "Order endpoint response times")
public class OrderController {

    @GetMapping("/{id}")
    public Order getOrder(@PathVariable Long id) { ... }

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest req) { ... }
}
```

**Prometheus output (auto-tagged with method and uri):**
```
http_orders_seconds_count{exception="none",method="GET",uri="/api/orders/{id}"} 150.0
http_orders_seconds_sum{...} 0.893
http_orders_seconds_0_95{...} 0.023
```

**Note:** Spring Boot also auto-instruments HTTP with `http.server.requests` via Spring MVC
metrics. `@Timed` lets you name the timer differently and add custom tags. For full HTTP
instrumentation, the auto-configured `http.server.requests` timer is usually sufficient.

---

### 7. Custom HealthIndicator

`OrderQueueHealthIndicator.java` reports **business-level health** beyond infrastructure:

```java
@Component("orderQueue")   // → visible at /actuator/health/orderQueue
public class OrderQueueHealthIndicator implements HealthIndicator {

    private static final long MAX_STUCK_PROCESSING = 100;
    private static final long DEGRADED_PENDING_THRESHOLD = 500;

    @Override
    public Health health() {
        long pendingCount    = orderRepository.countByStatus(Order.Status.PENDING);
        long processingCount = orderRepository.countByStatus(Order.Status.PROCESSING);
        long completedCount  = orderRepository.countByStatus(Order.Status.COMPLETED);

        if (processingCount > MAX_STUCK_PROCESSING) {
            // Returns HTTP 503 if show-components includes this
            return Health.down()
                    .withDetail("reason", "Too many stuck PROCESSING orders")
                    .withDetail("processing", processingCount)
                    .build();
        }

        if (pendingCount > DEGRADED_PENDING_THRESHOLD) {
            return Health.outOfService()
                    .withDetail("reason", "PENDING queue is very large")
                    .withDetail("pending", pendingCount)
                    .build();
        }

        return Health.up()
                .withDetail("pending", pendingCount)
                .withDetail("processing", processingCount)
                .withDetail("completed", completedCount)
                .build();
    }
}
```

**Health statuses:**
- `UP` — all fine
- `DOWN` — critical problem (affects overall health → Kubernetes readiness probe fails)
- `OUT_OF_SERVICE` — degraded but not critical
- `UNKNOWN` — unable to determine

**Health groups** (can be configured in `application.yml`):
```yaml
management:
  endpoint:
    health:
      group:
        readiness:
          include: db, orderQueue   # readiness probe fails if DB or queue is unhealthy
        liveness:
          include: ping             # liveness probe only checks if app is alive
```

---

### 8. Micrometer Tracing + Brave

The tracing stack:

```
Application code (@Observed / @Timed / manual Observation)
          │
          ▼
  ObservationRegistry (Micrometer Observation API)
          │
          ▼ micrometer-tracing-bridge-brave
    Brave Tracer (creates spans, manages trace context)
          │
          ▼ zipkin-reporter-brave
    ZipkinSpanHandler (batches + sends spans)
          │ HTTP POST /api/v2/spans
          ▼
    Zipkin Server (or Grafana Tempo)
```

**Configuration in `application.yml`:**
```yaml
management:
  tracing:
    sampling:
      probability: 1.0   # sample 100% of requests (use 0.1 in production)
```

**Zipkin URL** (default, configured by autoconfiguration):
```yaml
management:
  zipkin:
    tracing:
      endpoint: http://localhost:9411/api/v2/spans
```

**Propagation format**: B3 (Zipkin) by default — `X-B3-TraceId`, `X-B3-SpanId`, `X-B3-Sampled`
headers are automatically propagated by `RestTemplate` / `WebClient` when configured with
Micrometer's `ObservationRestTemplateCustomizer`.

---

### 9. Trace Context in Logs (MDC)

Micrometer Tracing **automatically injects** `traceId` and `spanId` into SLF4J's MDC on every
request. The log pattern in `application.yml` includes them:

```yaml
logging:
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} traceId=%X{traceId} spanId=%X{spanId} - %msg%n"
```

**Sample log output:**
```
2024-01-15 10:30:45 [http-nio-8093-exec-1] INFO  com.observability.service.OrderService
  traceId=3f9e8c7b1a2d5e4f spanId=a1b2c3d4 - Creating order: product=Widget, customer=cust-001
```

**Now you can correlate:**
- Take a `traceId` from an error log
- Paste it into Zipkin → see the full trace waterfall
- Or paste it into Grafana Loki → see all log lines for that trace

---

### 10. Structured JSON Logging

Instead of human-readable logs (hard to search/parse), the **Logstash encoder** writes each log
event as a JSON object. Configure in `logback-spring.xml`:

```xml
<configuration>
  <springProfile name="prod,docker">
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
      <encoder class="net.logstash.logback.encoder.LogstashEncoder">
        <!-- Automatically includes: timestamp, level, logger, message, traceId, spanId, thread -->
        <providers>
          <timestamp/>
          <logLevel/>
          <loggerName/>
          <message/>
          <mdc/>        <!-- includes traceId + spanId from Micrometer -->
          <stackTrace/>
        </providers>
      </encoder>
    </appender>
  </springProfile>
</configuration>
```

**JSON log output:**
```json
{
  "@timestamp": "2024-01-15T10:30:45.123Z",
  "level": "INFO",
  "logger_name": "com.observability.service.OrderService",
  "message": "Creating order: product=Widget, customer=cust-001",
  "traceId": "3f9e8c7b1a2d5e4f",
  "spanId": "a1b2c3d4",
  "thread_name": "http-nio-8093-exec-1"
}
```

---

### 11. Loki Log Aggregation

**Loki4j** pushes log batches to Grafana Loki without a log shipper sidecar:

```xml
<!-- logback-spring.xml -->
<appender name="LOKI" class="com.github.loki4j.logback.Loki4jAppender">
  <http>
    <url>http://loki:3100/loki/api/v1/push</url>
  </http>
  <format>
    <label>
      <!-- Loki stream labels — low cardinality only! -->
      <pattern>app=spring-observability,host=${HOSTNAME},level=%level</pattern>
    </label>
    <message>
      <pattern>%d{ISO8601} [%thread] %-5level %logger - %msg%n</pattern>
    </message>
  </format>
</appender>
```

**Grafana LogQL query** (search logs for a specific trace):
```logql
{app="spring-observability"} |= "traceId=3f9e8c7b1a2d5e4f"
```

**Loki design principle:** Labels should have **low cardinality** (fixed values like `app`,
`env`, `level`). Never use `traceId` or `userId` as a Loki label — that creates millions of
streams and kills Loki performance. Instead, keep them in the log message and use `|=` filter.

---

### 12. Prometheus + Grafana Setup

**Prometheus scrape config** (`prometheus.yml`):
```yaml
scrape_configs:
  - job_name: 'spring-observability'
    metrics_path: '/actuator/prometheus'
    scrape_interval: 15s
    static_configs:
      - targets: ['app:8093']    # service name in Docker Compose
```

**Key metrics to dashboard in Grafana:**

| Panel | PromQL |
|---|---|
| Request rate | `rate(http_server_requests_seconds_count[1m])` |
| p95 latency | `histogram_quantile(0.95, rate(http_server_requests_seconds_bucket[5m]))` |
| Error rate | `rate(http_server_requests_seconds_count{status=~"5.."}[1m])` |
| Orders created/min | `rate(orders_created_total[1m]) * 60` |
| Pending orders | `orders_pending_count` |
| JVM heap used | `jvm_memory_used_bytes{area="heap"}` |
| GC pause time | `rate(jvm_gc_pause_seconds_sum[5m])` |
| DB pool active | `hikaricp_connections_active` |

**Alerting rule example** (`prometheus-rules.yml`):
```yaml
groups:
  - name: spring-observability
    rules:
      - alert: HighErrorRate
        expr: rate(http_server_requests_seconds_count{status=~"5.."}[5m]) > 0.1
        for: 2m
        labels:
          severity: warning
        annotations:
          summary: "High 5xx error rate on {{ $labels.uri }}"
```

---

## REST API Reference

| Method | Endpoint | Description | Request Body | Response |
|---|---|---|---|---|
| `GET` | `/api/orders` | List orders; filter by `?status=PENDING` | — | `200 OK` + `List<Order>` |
| `GET` | `/api/orders/{id}` | Get order by ID | — | `200 OK` + `Order` |
| `POST` | `/api/orders` | Create new order | `CreateOrderRequest` | `201 Created` + `Order` |
| `POST` | `/api/orders/{id}/process` | Move PENDING → PROCESSING | — | `200 OK` + `Order` |
| `POST` | `/api/orders/{id}/complete` | Move PROCESSING → COMPLETED | — | `200 OK` + `Order` |
| `POST` | `/api/orders/{id}/cancel` | Cancel order (any non-COMPLETED state) | — | `200 OK` + `Order` |
| `DELETE` | `/api/orders/{id}` | Delete order | — | `204 No Content` |
| `GET` | `/api/orders/stats` | Counts by status + total revenue | — | `200 OK` + stats map |

**Create Order Request:**
```json
{
  "product": "Spring Boot Masterclass",
  "quantity": 1,
  "amount": 49.99,
  "customerId": "cust-001"
}
```

---

## Actuator Endpoints

| Endpoint | Description |
|---|---|
| `GET /actuator/health` | Overall health (UP/DOWN/OUT_OF_SERVICE) |
| `GET /actuator/health/orderQueue` | Custom business health indicator |
| `GET /actuator/health/db` | Database connectivity |
| `GET /actuator/prometheus` | All metrics in Prometheus text format |
| `GET /actuator/metrics` | List all metric names |
| `GET /actuator/metrics/orders.created.total` | Details for a specific metric |
| `GET /actuator/info` | App name, version, build info |
| `GET /actuator/env` | Environment properties (sensitive values masked) |
| `GET /actuator/mappings` | All `@RequestMapping` routes |

**Sample health response:**
```json
{
  "status": "UP",
  "components": {
    "db":          { "status": "UP" },
    "orderQueue":  { "status": "UP", "details": { "pending": 3, "processing": 1, "completed": 42 } },
    "diskSpace":   { "status": "UP" },
    "ping":        { "status": "UP" }
  }
}
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+
- (Optional) Docker for Prometheus, Grafana, Zipkin, Loki

### Run Locally

```bash
cd 12-spring-observability-masterclass
./mvnw spring-boot:run
```

Application starts on `http://localhost:8093`.

### Access Metrics

```bash
# All Prometheus metrics
curl http://localhost:8093/actuator/prometheus

# Filter for order metrics
curl -s http://localhost:8093/actuator/prometheus | grep "^orders"

# Health check
curl http://localhost:8093/actuator/health | jq .

# Create some orders to generate metrics
curl -X POST http://localhost:8093/api/orders \
  -H "Content-Type: application/json" \
  -d '{"product":"Test","quantity":1,"amount":29.99,"customerId":"cust-001"}'
```

### With Full Observability Stack (Docker Compose)

If you add a `docker-compose.yml` with Prometheus, Grafana, Zipkin and Loki:

```yaml
services:
  prometheus:
    image: prom/prometheus:v2.51.0
    ports: ["9090:9090"]
    volumes:
      - ./docker/prometheus/prometheus.yml:/etc/prometheus/prometheus.yml

  grafana:
    image: grafana/grafana:10.3.0
    ports: ["3000:3000"]
    environment:
      GF_SECURITY_ADMIN_PASSWORD: admin

  zipkin:
    image: openzipkin/zipkin:3
    ports: ["9411:9411"]

  loki:
    image: grafana/loki:2.9.5
    ports: ["3100:3100"]
```

Access:
- Grafana: http://localhost:3000 (admin/admin)
- Prometheus: http://localhost:9090
- Zipkin: http://localhost:9411

---

## Running the Tests

```bash
# All tests (unit + integration)
./mvnw test

# Specific test class
./mvnw test -Dtest=OrderMetricsTest
./mvnw test -Dtest=OrderQueueHealthIndicatorTest
./mvnw test -Dtest=ObservabilityIntegrationTest
```

**`OrderMetricsTest`** — verifies counters increment correctly:
```java
@Test
void recordOrderCreated_incrementsCounter() {
    double before = orderMetrics.getOrdersCreatedCounter().count();
    orderMetrics.recordOrderCreated(49.99);
    assertThat(orderMetrics.getOrdersCreatedCounter().count()).isEqualTo(before + 1);
}
```

**`OrderQueueHealthIndicatorTest`** — tests all three health states (UP / DOWN / OUT_OF_SERVICE)
by mocking `OrderRepository.countByStatus()`.

**`ObservabilityIntegrationTest`** — full stack with `@SpringBootTest` + H2:
- Creates an order → processes it → completes it → verifies status at each step
- Checks `/api/orders/stats` endpoint returns correct counts

---

## Configuration Reference

```yaml
server:
  port: 8093

spring:
  application:
    name: spring-observability-masterclass
  datasource:
    url: jdbc:h2:mem:observabilitydb;DB_CLOSE_DELAY=-1
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: false

management:
  endpoints:
    web:
      exposure:
        include: "*"          # expose ALL actuator endpoints
  endpoint:
    health:
      show-details: always    # show component details in health response
  tracing:
    sampling:
      probability: 1.0        # 100% sampling (use 0.1 in production)
  zipkin:
    tracing:
      endpoint: http://localhost:9411/api/v2/spans

logging:
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} traceId=%X{traceId} spanId=%X{spanId} - %msg%n"
```

### Key Configuration Properties

| Property | Default | Description |
|---|---|---|
| `management.tracing.sampling.probability` | `1.0` | 1.0 = 100% tracing; use 0.05–0.1 in production |
| `management.zipkin.tracing.endpoint` | `http://localhost:9411/api/v2/spans` | Zipkin / Tempo endpoint |
| `management.endpoints.web.exposure.include` | `"*"` | Expose all actuator endpoints |
| `management.endpoint.health.show-details` | `always` | Show component details; use `when-authorized` in prod |

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `Counter` | `OrderMetrics.java` | Monotonically increasing; use `rate()` in Prometheus to get events/second |
| `Timer` | `OrderMetrics.java` | Records count + duration; `publishPercentiles` computes p50/p95/p99 in-JVM |
| `Gauge` | `OrderMetrics.java` | Pulls live value on scrape; pass stable Spring bean as state object to avoid GC |
| `DistributionSummary` | `OrderMetrics.java` | For non-time distributions ($ amounts, bytes); same API as Timer |
| `@Observed` | `OrderService.java` | Declares an observation (span + timer); requires AOP + tracing bridge on classpath |
| `@Timed` | `OrderController.java` | Measures HTTP method latency; class-level applies to all endpoints |
| Custom `HealthIndicator` | `OrderQueueHealthIndicator.java` | Business health beyond DB/disk; returns UP/DOWN/OUT_OF_SERVICE with details |
| Trace in MDC | `application.yml` log pattern | `%X{traceId}` in Logback pattern — correlate log lines to Zipkin spans |
| Structured JSON logging | `logback-spring.xml` | `LogstashEncoder` outputs JSON; index in Elasticsearch or query in Loki |
| Loki4j appender | `logback-spring.xml` | Pushes logs directly to Loki; no Promtail/Fluentd sidecar needed |
| Loki label cardinality | — | Never use high-cardinality values (traceId, userId) as Loki stream labels — put them in the message |
| Sampling probability | `application.yml` | `1.0` for dev; `0.05`–`0.1` for production to limit Zipkin storage costs |
| `publishPercentileHistogram` | `OrderMetrics.java` (comment) | Required for multi-pod `histogram_quantile()`; `publishPercentiles` only works for single-instance |
| Actuator exposure | `application.yml` | `include: "*"` for dev; restrict to `health,info,prometheus` in production |
