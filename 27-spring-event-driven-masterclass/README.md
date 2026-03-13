# 27 — Spring Event-Driven Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A comprehensive guide to event-driven architecture using Spring's application event framework — covering synchronous events, asynchronous listeners, transactional event listeners, and the Transactional Outbox Pattern. |
| **Why does it matter?** | Decouples business logic from side effects (notifications, audit, inventory); prevents cascading failures; enables reliable messaging even when external brokers are unavailable. |
| **Core framework** | Spring ApplicationEventPublisher, `@EventListener`, `@TransactionalEventListener`, `@Async`, `@Scheduled` |
| **Port** | `8099` |
| **Database** | H2 in-memory (`eventsdb`) |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Event Classes](#event-classes)
4. [Publishing Events: OrderService](#publishing-events-orderservice)
5. [@EventListener — Synchronous Listeners](#eventlistener--synchronous-listeners)
6. [@Async + @EventListener — Async Listeners](#async--eventlistener--async-listeners)
7. [@TransactionalEventListener — Transaction-bound Listeners](#transactionaleventlistener--transaction-bound-listeners)
8. [Transactional Outbox Pattern](#transactional-outbox-pattern)
9. [Async Configuration](#async-configuration)
10. [Listener Ordering: @Order](#listener-ordering-order)
11. [API Reference](#api-reference)
12. [Running the Project](#running-the-project)
13. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
HTTP Request
     │
     ▼
┌─────────────────────────────────────────────────────────────┐
│                    OrderService (@Transactional)             │
│                                                              │
│  1. orderRepository.save(order)        ──► orders table     │
│  2. eventPublisher.publishEvent(...)   ──► Sync listeners   │
│  3. outboxRepository.save(outbox)      ──► outbox_events    │
│                         │                   (same TX!)      │
└─────────────────────────┼───────────────────────────────────┘
                          │ synchronous
                    ┌─────▼──────────────────────┐
                    │  Spring Event Bus           │
                    └─────────────────────────────┘
                          │
           ┌──────────────┼───────────────┬──────────────────┐
           ▼              ▼               ▼                  ▼
  ┌──────────────┐ ┌──────────────┐ ┌─────────────┐ ┌───────────────┐
  │EmailListener │ │InventoryLis. │ │AuditListener│ │TransactionalL.│
  │ @Order(1)    │ │ @Order(2)    │ │ @Order(3)   │ │BEFORE_COMMIT  │
  │ @EventList.  │ │ @EventList.  │ │ @EventList. │ │AFTER_COMMIT   │
  │ synchronous  │ │ synchronous  │ │ synchronous │ │AFTER_ROLLBACK │
  └──────────────┘ └──────────────┘ └─────────────┘ └───────────────┘
                                                             │
           ┌─────────────────────────────────────────────────┤
           │                 Async (separate thread)          │
           ▼
  ┌──────────────────────────────┐
  │ AsyncNotificationListener    │
  │ @Async("eventTaskExecutor")  │
  │ Push notifications, SMS      │
  └──────────────────────────────┘

  ┌────────────────────────────────────────────────┐
  │ OutboxRelay (@Scheduled every 5s)              │
  │ Polls outbox_events WHERE published=false      │
  │ Publishes to Kafka/RabbitMQ (logs in demo)     │
  │ Marks rows as published                        │
  └────────────────────────────────────────────────┘
```

---

## Project Structure

```
src/main/java/com/events/
├── event/
│   ├── OrderCreatedEvent.java
│   ├── OrderShippedEvent.java
│   ├── OrderCancelledEvent.java
│   ├── PaymentProcessedEvent.java
│   ├── UserRegisteredEvent.java
│   └── LowStockEvent.java
├── listener/
│   ├── EmailNotificationListener.java   # @EventListener @Order(1)
│   ├── InventoryListener.java           # @EventListener @Order(2)
│   ├── AuditListener.java               # @EventListener @Order(3)
│   ├── AsyncNotificationListener.java   # @Async @EventListener
│   └── TransactionalOrderListener.java  # @TransactionalEventListener
├── outbox/
│   └── OutboxRelay.java                 # @Scheduled poller
├── model/
│   ├── Order.java
│   ├── OutboxEvent.java
│   └── AuditLog.java
├── service/
│   └── OrderService.java
└── config/
    └── AsyncConfig.java
```

---

## Event Classes

Spring events are plain Java objects (POJOs). Extending `ApplicationEvent` is optional since Spring 4.2.

### ApplicationEvent Subclass (classic style)

```java
public class OrderCreatedEvent extends ApplicationEvent {
    private final Order order;

    public OrderCreatedEvent(Object source, Order order) {
        super(source);        // source = publisher (usually 'this')
        this.order = order;
    }

    public Order getOrder() { return order; }
}
```

### POJO Event (modern style since Spring 4.2)

```java
// No need to extend ApplicationEvent — Spring wraps it in PayloadApplicationEvent
public class PaymentProcessedEvent {
    private final Long orderId;
    private final String transactionId;
    private final Status status;
    private final BigDecimal amount;

    public enum Status { SUCCESS, FAILED, PENDING }

    // constructor + getters
}
```

> **POJO events** are simpler but lack the `getSource()` / `getTimestamp()` fields of `ApplicationEvent`. Choose based on whether you need those metadata fields.

---

## Publishing Events: OrderService

```java
@Service
public class OrderService {

    private final ApplicationEventPublisher eventPublisher;
    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        Order saved = orderRepository.save(new Order(...));

        // 1. Synchronous event — all sync listeners run NOW, inside this tx
        eventPublisher.publishEvent(new OrderCreatedEvent(this, saved));

        // 2. Outbox row — persisted ATOMICALLY with the order in the same tx
        outboxEventRepository.save(new OutboxEvent(
            "Order", String.valueOf(saved.getId()), "OrderCreated", buildPayload(saved)));

        return saved;
    }

    @Transactional
    public Order shipOrder(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(...);
        order.ship();

        eventPublisher.publishEvent(new OrderShippedEvent(this, order, trackingNumber));

        // POJO event — Spring wraps automatically
        eventPublisher.publishEvent(new PaymentProcessedEvent(
            order.getId(), txId, Status.SUCCESS, order.getTotalAmount()));

        return orderRepository.save(order);
    }
}
```

### Event Flow During createOrder()

```
createOrder()
  │
  ├── orderRepository.save()          → INSERT into orders
  │
  ├── eventPublisher.publishEvent()   → dispatches OrderCreatedEvent
  │     ├── EmailListener.onOrderCreated()   [runs in same thread]
  │     ├── InventoryListener.onOrderCreated()
  │     ├── AuditListener.onOrderCreated()   → INSERT into audit_log
  │     └── TransactionalListener.onOrderCreatedBeforeCommit()
  │
  ├── outboxEventRepository.save()    → INSERT into outbox_events
  │
  └── @Transactional commits
        └── TransactionalListener.onOrderCreatedAfterCommit()  ← fires here
```

---

## @EventListener — Synchronous Listeners

Synchronous listeners run in the **same thread** and **same transaction** as the publisher. If a listener throws, it propagates to the publisher and can roll back the transaction.

### EmailNotificationListener

```java
@Component
@Order(1)   // runs first among sync listeners
public class EmailNotificationListener {

    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        // Simulates sending email — runs synchronously in publisher's thread
        log.info("[EMAIL] Order confirmation sent to {}", event.getOrder().getCustomerEmail());
    }

    @EventListener
    public void onOrderShipped(OrderShippedEvent event) {
        log.info("[EMAIL] Shipment notification sent — tracking: {}", event.getTrackingNumber());
    }
}
```

### AuditListener — Writes to DB

```java
@Component
@Order(3)   // runs last — captures final state after all other listeners
public class AuditListener {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        String desc = String.format("Order #%d created by %s for %s x%d (total: %s)",
            event.getOrder().getId(), event.getOrder().getCustomerEmail(),
            event.getOrder().getProductName(), event.getOrder().getQuantity(),
            event.getOrder().getTotalAmount());
        auditLogRepository.save(new AuditLog("OrderCreated", desc));
    }

    @EventListener
    public void onPaymentProcessed(PaymentProcessedEvent event) {
        // Listens to POJO event — Spring unwraps PayloadApplicationEvent automatically
        String desc = String.format("Payment %s for order #%d — tx: %s, amount: %s",
            event.getStatus(), event.getOrderId(), event.getTransactionId(), event.getAmount());
        auditLogRepository.save(new AuditLog("PaymentProcessed", desc));
    }
}
```

---

## @Async + @EventListener — Async Listeners

Adding `@Async` to an `@EventListener` runs it in a **separate thread** from a configured thread pool. The publisher does **not** wait for the listener to complete.

```java
@Component
public class AsyncNotificationListener {

    @Async("eventTaskExecutor")   // named executor from AsyncConfig
    @EventListener
    public void onOrderCreatedAsync(OrderCreatedEvent event) throws InterruptedException {
        log.info("[ASYNC] [{}] Sending push notification for order #{}",
            Thread.currentThread().getName(), event.getOrder().getId());
        Thread.sleep(10); // simulate external service call latency
        log.info("[ASYNC] Push notification sent for order #{}", event.getOrder().getId());
    }

    @Async("eventTaskExecutor")
    @EventListener
    public void onOrderShippedAsync(OrderShippedEvent event) {
        log.info("[ASYNC] SMS notification for order #{} tracking={}",
            event.getOrder().getId(), event.getTrackingNumber());
    }
}
```

### @Async vs Synchronous Comparison

| Aspect | `@EventListener` | `@Async @EventListener` |
|--------|-----------------|------------------------|
| Thread | Publisher's thread | Separate pool thread |
| Publisher waits? | Yes | No |
| Same transaction? | Yes | No (new context) |
| Exception handling | Propagates to publisher | Logged, not propagated |
| Use case | Audit, data updates | Notifications, webhooks |
| Rollback safety | Yes — if listener throws, tx rolls back | No — runs after publisher returns |

---

## @TransactionalEventListener — Transaction-bound Listeners

`@TransactionalEventListener` ties listener execution to a specific **transaction lifecycle phase**:

| Phase | When it fires | Typical use case |
|-------|--------------|-----------------|
| `BEFORE_COMMIT` | Just before commit — can still abort | Last-minute validation, fraud check |
| `AFTER_COMMIT` *(default)* | After successful commit — data is durable | External integration, Kafka, webhooks |
| `AFTER_ROLLBACK` | After rollback | Compensation, cleanup, notifications |
| `AFTER_COMPLETION` | After commit **or** rollback | Metrics, tracing, logging |

```java
@Component
public class TransactionalOrderListener {

    /**
     * AFTER_COMMIT — safest phase: order is durably in DB before we notify external systems.
     * If we send a Kafka message here, we know the order actually exists.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreatedAfterCommit(OrderCreatedEvent event) {
        log.info("[TX:AFTER_COMMIT] Order #{} confirmed in DB — notifying external systems",
            event.getOrder().getId());
        // In production: kafkaTemplate.send("orders-topic", event);
    }

    /**
     * BEFORE_COMMIT — can abort the transaction by throwing an exception.
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onOrderCreatedBeforeCommit(OrderCreatedEvent event) {
        log.info("[TX:BEFORE_COMMIT] Pre-commit checks for order #{}",
            event.getOrder().getId());
        // Throwing here rolls back the ENTIRE transaction including the order INSERT
    }

    /**
     * AFTER_ROLLBACK — compensation when order creation fails.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void onOrderCreatedRolledBack(OrderCreatedEvent event) {
        log.warn("[TX:AFTER_ROLLBACK] Order creation rolled back — compensating for {}",
            event.getOrder().getCustomerEmail());
        // Release pre-allocated resources, refund, alert ops team, etc.
    }
}
```

### Why Not Just `@EventListener` + `@Async`?

```
Problem: @Async @EventListener fires immediately when publishEvent() is called —
BEFORE the transaction commits. If the commit fails, the notification was already sent.

Solution: @TransactionalEventListener(phase = AFTER_COMMIT)
fires ONLY after the data is durably saved.

Example without TransactionalEventListener:
  1. publishEvent(OrderCreated)
  2. Async listener sends email "Your order is confirmed!" ← email sent
  3. DB commit fails (disk full, deadlock)
  4. Order never saved, but email already sent ← DATA INCONSISTENCY

With @TransactionalEventListener(AFTER_COMMIT):
  1. publishEvent(OrderCreated) ← stored internally
  2. DB commit succeeds
  3. THEN email is sent ← safe, order definitely exists
```

---

## Transactional Outbox Pattern

The Outbox Pattern solves the **dual-write problem**: how to update the database AND send a message to a broker atomically.

### The Problem

```
WITHOUT Outbox Pattern:
  1. Save order to DB     ← succeeds
  2. Publish to Kafka     ← broker down? message LOST!

  OR:
  1. Publish to Kafka     ← succeeds
  2. Save order to DB     ← DB error? phantom message in Kafka!
```

### The Solution

```
WITH Outbox Pattern:
  Transaction {
    1. INSERT into orders
    2. INSERT into outbox_events    ← SAME atomic transaction
  }

  Later (OutboxRelay, every 5s):
    SELECT * FROM outbox_events WHERE published = false
    FOR each event:
      kafkaTemplate.send(event.payload)  ← to Kafka/RabbitMQ
      UPDATE outbox_events SET published = true
```

### OutboxEvent Entity

```java
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id @GeneratedValue
    private Long id;

    private String aggregateType;   // "Order"
    private String aggregateId;     // "42"
    private String eventType;       // "OrderCreated"

    @Column(columnDefinition = "TEXT")
    private String payload;         // JSON event payload

    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
    private boolean published;

    public void markPublished() {
        this.published = true;
        this.publishedAt = LocalDateTime.now();
    }
}
```

### OutboxRelay — The Polling Forwarder

```java
@Component
public class OutboxRelay {

    @Scheduled(fixedDelay = 5000)    // runs every 5 seconds
    @Transactional
    public void relay() {
        List<OutboxEvent> pending =
            outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();

        for (OutboxEvent evt : pending) {
            try {
                // Production: kafkaTemplate.send("orders-topic", evt.getPayload());
                log.info("[OUTBOX] Publishing {} for {}#{}",
                    evt.getEventType(), evt.getAggregateType(), evt.getAggregateId());

                evt.markPublished();
                outboxEventRepository.save(evt);

            } catch (Exception e) {
                log.error("[OUTBOX] Failed to publish #{}: {}", evt.getId(), e.getMessage());
                // NOT marked as published — will be retried on next poll
            }
        }
    }
}
```

### Outbox Pattern Properties

| Property | Guarantee |
|---------|-----------|
| **No message loss** | Event row is saved in the same DB transaction as the business data |
| **At-least-once delivery** | Relay retries on failure — idempotent consumer required |
| **Ordering** | `ORDER BY created_at ASC` preserves per-aggregate ordering |
| **Broker independence** | Business TX succeeds even if Kafka/RabbitMQ is down |

---

## Async Configuration

```java
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig implements AsyncConfigurer {

    @Value("${app.async.core-pool-size:4}")
    private int corePoolSize;

    @Value("${app.async.max-pool-size:8}")
    private int maxPoolSize;

    @Value("${app.async.queue-capacity:100}")
    private int queueCapacity;

    @Value("${app.async.thread-name-prefix:event-async-}")
    private String threadNamePrefix;

    @Bean("eventTaskExecutor")
    public Executor eventTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    // Default executor for any other @Async methods
    @Override
    public Executor getAsyncExecutor() {
        return eventTaskExecutor();
    }
}
```

### Thread Pool Config

```yaml
app:
  async:
    core-pool-size: 4       # Always-alive threads
    max-pool-size: 8        # Burst capacity
    queue-capacity: 100     # Buffered tasks before expanding pool
    thread-name-prefix: event-async-  # Thread names in logs/profilers
```

---

## Listener Ordering: @Order

When multiple `@EventListener` methods listen to the same event, `@Order` controls execution sequence:

```java
@Component @Order(1) public class EmailNotificationListener { ... }  // first
@Component @Order(2) public class InventoryListener { ... }          // second
@Component @Order(3) public class AuditListener { ... }              // last
```

> `@Order(1)` = highest priority (runs first). Lower number = higher priority.
> Listeners without `@Order` have a default order of `Ordered.LOWEST_PRECEDENCE`.

---

## API Reference

| Method | Path | Body | Description |
|--------|------|------|-------------|
| `POST` | `/api/orders` | `CreateOrderRequest` | Create order (fires OrderCreatedEvent) |
| `POST` | `/api/orders/{id}/ship` | — | Ship order (fires OrderShippedEvent + PaymentProcessedEvent) |
| `POST` | `/api/orders/{id}/cancel` | `{ "reason": "..." }` | Cancel order (fires OrderCancelledEvent) |
| `GET` | `/api/orders` | — | List all orders |
| `GET` | `/api/orders/{id}` | — | Get order by ID |
| `POST` | `/api/users/register` | `RegisterUserRequest` | Register user (fires UserRegisteredEvent) |

### cURL Examples

**Create an order:**
```bash
curl -X POST http://localhost:8099/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerEmail": "customer@example.com",
    "productName": "Laptop Pro",
    "quantity": 2,
    "totalAmount": 2999.98
  }'
```

**Ship an order:**
```bash
curl -X POST http://localhost:8099/api/orders/1/ship
```

**Cancel an order:**
```bash
curl -X POST http://localhost:8099/api/orders/1/cancel \
  -H "Content-Type: application/json" \
  -d '{"reason": "Customer requested cancellation"}'
```

**H2 Console:** `http://localhost:8099/h2-console` (JDBC URL: `jdbc:h2:mem:eventsdb`)

---

## Running the Project

```bash
cd /Users/raygapu/purushotham/projects/27-spring-event-driven-masterclass
./mvnw spring-boot:run
```

Application starts on port **8099**.

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **`ApplicationEventPublisher`** | Spring's built-in synchronous event bus — no extra infrastructure required |
| **POJO events** | Since Spring 4.2, events don't need to extend `ApplicationEvent` — plain objects work |
| **Sync listener in same TX** | Sync listeners share the publisher's transaction — throwing rolls back everything |
| **`@Async @EventListener`** | Fires in a separate thread after `publishEvent()` returns — runs OUTSIDE the original transaction |
| **`@TransactionalEventListener`** | Fires at a specific TX phase — `AFTER_COMMIT` is the safe default for external integrations |
| **BEFORE_COMMIT power** | Throwing in a `BEFORE_COMMIT` listener rolls back the whole transaction — use for critical pre-flight checks |
| **AFTER_ROLLBACK** | Compensation pattern — undo pre-allocated resources, notify ops, etc. |
| **Outbox Pattern** | Solves dual-write: insert event row in the same DB TX as business data, relay polls and publishes asynchronously |
| **At-least-once delivery** | Outbox relay retries on failure — consumers must be idempotent |
| **`@Order` on listeners** | Controls execution order among synchronous listeners for the same event type |
| **Named executor** | `@Async("eventTaskExecutor")` pins async work to a specific, tuned thread pool |
| **`CallerRunsPolicy`** | When queue is full, the calling thread runs the task directly — provides backpressure without dropping events |
