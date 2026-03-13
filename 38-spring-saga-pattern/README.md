# 38 — Spring Saga Pattern

> **Distributed transaction management with the Saga pattern** — choreography vs orchestration, `OrderSagaOrchestrator` state machine, transactional outbox for Kafka, idempotent consumers, compensating transactions, and `SagaLog` for observability.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 |
| **Server port** | 8110 |
| **Database** | H2 in-memory (`sagadb`) |
| **Messaging** | Apache Kafka (localhost:9092) |
| **Key problem** | Microservices cannot use `@Transactional` across services; Sagas break a distributed transaction into a sequence of local transactions with compensation |
| **Why it matters** | Sagas are the industry standard for maintaining data consistency in microservice architectures without 2PC |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Choreography vs Orchestration](#choreography-vs-orchestration)
4. [Saga State Machine](#saga-state-machine)
5. [OrderSagaOrchestrator — Driving the State Machine](#ordersagaorchestrator--driving-the-state-machine)
6. [Transactional Outbox Pattern](#transactional-outbox-pattern)
7. [Kafka Event Consumers](#kafka-event-consumers)
8. [Idempotency Service — At-Least-Once Safety](#idempotency-service--at-least-once-safety)
9. [Compensating Transactions](#compensating-transactions)
10. [SagaLog — Observability](#sagalog--observability)
11. [API Reference](#api-reference)
12. [Running with Docker](#running-with-docker)
13. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
                         ┌──────────────────────────────────────────────────┐
                         │              Kafka Topics                         │
                         │                                                   │
  HTTP POST              │  order-created ──────────────────────────────┐   │
  /api/orders ──▶ Orchestrator                                           │   │
                   │      │  payment-result ─────────────────────────┐  │   │
                   │      │  inventory-result ───────────────────┐    │  │   │
                   │      │  shipping-result ─────────────────┐  │    │  │   │
                   │      └──────────────────────────────────┼──┼────┼──┘   │
                   │                                          │  │    │       │
                   │  Outbox Table (H2)                        │  │    │       │
                   │  ┌──────────────────────────────────┐    │  │    │       │
                   │  │ OutboxEvent (published=false)      │    │  │    │       │
                   └─▶│   aggregateId, topic, payload      │    │  │    │       │
                       └──────────────────┬───────────────┘    │  │    │       │
                                          │                     │  │    │       │
                        OutboxPublisher   │                     │  │    │       │
                        @Scheduled 500ms ─┘                     │  │    │       │
                                                                 │  │    │       │
┌────────────────────────────────────────────────────────────────┼──┼────┼─────┐
│  PaymentEventConsumer         ◀──────────────────────────────── ┘  │    │    │
│    processPayment()                                                  │    │    │
│    → orchestrator.onPaymentResult()                                  │    │    │
│    → kafkaTemplate.send("payment-result")                            │    │    │
│                                                                      │    │    │
│  InventoryEventConsumer       ◀──────────────────────────────────── ┘    │    │
│    reserveInventory()                                                      │    │
│    → orchestrator.onInventoryResult()                                      │    │
│    → kafkaTemplate.send("inventory-result")                                │    │
│                                                                             │    │
│  ShippingEventConsumer        ◀──────────────────────────────────────────  ┘    │
│    arrangeShipping()                                                              │
│    → orchestrator.onShippingResult()                                              │
│    → kafkaTemplate.send("shipping-result")                                        │
└───────────────────────────────────────────────────────────────────────────────────┘

SagaState persisted in Order.sagaState (H2) throughout the flow
SagaLog records every state transition for audit/debugging
```

---

## Project Structure

```
38-spring-saga-pattern/
├── pom.xml
└── src/main/java/com/saga/
    ├── SpringSagaPatternApplication.java
    ├── api/
    │   ├── OrderController.java              # POST /api/orders → start saga
    │   └── GlobalExceptionHandler.java
    ├── dto/
    │   ├── CreateOrderRequest.java
    │   └── OrderResponse.java
    ├── event/
    │   ├── OrderCreatedEvent.java            # Event published when saga starts
    │   ├── PaymentResultEvent.java           # Payment service reply
    │   ├── InventoryResultEvent.java         # Inventory service reply
    │   ├── ShippingResultEvent.java          # Shipping service reply
    │   └── OrderCancelledEvent.java          # Compensation event
    ├── kafka/
    │   ├── KafkaTopicConfig.java             # @Bean NewTopic declarations
    │   ├── SagaEventProducer.java            # KafkaTemplate wrapper
    │   ├── PaymentEventConsumer.java         # @KafkaListener on "order-created"
    │   ├── InventoryEventConsumer.java       # @KafkaListener on "payment-result"
    │   └── ShippingEventConsumer.java        # @KafkaListener on "inventory-result"
    ├── model/
    │   ├── Order.java                        # @Entity with sagaState field
    │   ├── SagaState.java                    # enum: all possible states
    │   ├── SagaLog.java                      # @Entity: state transition log
    │   ├── OutboxEvent.java                  # @Entity: transactional outbox
    │   └── ProcessedEvent.java              # @Entity: idempotency tracking
    ├── repository/
    │   ├── OrderRepository.java
    │   ├── SagaLogRepository.java
    │   ├── OutboxEventRepository.java
    │   └── ProcessedEventRepository.java
    └── service/
        ├── OrderSagaOrchestrator.java        # State machine + compensation
        ├── OutboxPublisher.java              # @Scheduled: poll outbox → Kafka
        ├── IdempotencyService.java           # Deduplication with REQUIRES_NEW
        ├── PaymentService.java               # Simulated payment logic
        ├── InventoryService.java             # Simulated inventory reservation
        └── ShippingService.java              # Simulated shipping arrangement
```

---

## Choreography vs Orchestration

### Choreography (Event-Driven, No Central Coordinator)

```
Order Service              Payment Service         Inventory Service
     │                           │                        │
     │── OrderCreated ──────────▶│                        │
     │                           │── PaymentProcessed ───▶│
     │                           │                        │── InventoryReserved ──▶ (Shipping...)
```

**Pros:** Loose coupling, no single point of failure  
**Cons:** Difficult to track overall state, complex debugging

### Orchestration (Central State Machine — Used Here)

```
                    OrderSagaOrchestrator
                           │
        ┌──────────────────┼──────────────────┐
        │                  │                   │
 PaymentService    InventoryService    ShippingService
        │                  │                   │
        └──────────────────┼──────────────────┘
                           │
                     SagaState track
```

**Pros:** Single view of saga state, easy to debug, explicit compensation  
**Cons:** Orchestrator can become a bottleneck

---

## Saga State Machine

```
STARTED
  → PAYMENT_PENDING
  ├── success → PAYMENT_SUCCESS → INVENTORY_PENDING
  │   ├── success → INVENTORY_SUCCESS → SHIPPING_PENDING
  │   │   ├── success → SHIPPING_SUCCESS → COMPLETED ✅
  │   │   └── failure → SHIPPING_FAILED → COMPENSATING → COMPENSATED
  │   └── failure → INVENTORY_FAILED → COMPENSATING → COMPENSATED
  └── failure → PAYMENT_FAILED → COMPENSATING → COMPENSATED
```

All states in `SagaState` enum:

```java
public enum SagaState {
    STARTED,
    PAYMENT_PENDING, PAYMENT_SUCCESS, PAYMENT_FAILED,
    INVENTORY_PENDING, INVENTORY_SUCCESS, INVENTORY_FAILED,
    SHIPPING_PENDING, SHIPPING_SUCCESS, SHIPPING_FAILED,
    COMPLETED,          // ← happy path terminal
    COMPENSATING,
    COMPENSATED,        // ← compensation terminal
    FAILED
}
```

---

## OrderSagaOrchestrator — Driving the State Machine

```java
@Service
public class OrderSagaOrchestrator {

    // Step 1: Start the saga (called from REST controller)
    @Transactional
    public Order startSaga(String customerId, String productId, int qty, BigDecimal amount) {
        String correlationId = UUID.randomUUID().toString();  // ties all events together

        Order order = orderRepository.save(new Order(customerId, productId, qty, amount, correlationId));

        transition(order, SagaState.STARTED, SagaState.PAYMENT_PENDING, "startSaga", "Payment step queued");

        // Save event to OUTBOX in same transaction (atomically)
        OrderCreatedEvent event = new OrderCreatedEvent(UUID.randomUUID().toString(),
            order.getId(), correlationId, customerId, productId, qty, amount);
        saveOutboxEvent(order.getId(), "OrderCreatedEvent", "order-created", event);

        return order;
    }

    // Step 2: Payment result received from Kafka
    @Transactional
    public void onPaymentResult(PaymentResultEvent event) {
        Order order = findOrder(event.getOrderId());
        if (event.isSuccess()) {
            transition(order, PAYMENT_PENDING, PAYMENT_SUCCESS, ...);
            transition(order, PAYMENT_SUCCESS, INVENTORY_PENDING, ...);
        } else {
            transition(order, PAYMENT_PENDING, PAYMENT_FAILED, ...);
            compensate(order, event.getFailureReason());  // trigger rollback
        }
    }

    // Step 3: Inventory result
    @Transactional
    public void onInventoryResult(InventoryResultEvent event) { ... }

    // Step 4: Shipping result
    @Transactional
    public void onShippingResult(ShippingResultEvent event) {
        Order order = findOrder(event.getOrderId());
        if (event.isSuccess()) {
            transition(order, SHIPPING_PENDING, SHIPPING_SUCCESS, ...);
            transition(order, SHIPPING_SUCCESS, COMPLETED, ...);   // ← happy path done!
        } else {
            compensate(order, event.getFailureReason());
        }
    }

    // Compensation: emit OrderCancelledEvent
    private void compensate(Order order, String reason) {
        transition(order, order.getSagaState(), COMPENSATING, "compensate", reason);
        order.setFailureReason(reason);
        orderRepository.save(order);

        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
            UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(), reason);
        saveOutboxEvent(order.getId(), "OrderCancelledEvent", "order-cancelled", cancelledEvent);

        transition(order, COMPENSATING, COMPENSATED, "compensate", "Compensation complete");
    }

    // Atomic: update SagaState + write SagaLog in same transaction
    private void transition(Order order, SagaState from, SagaState to, String step, String details) {
        sagaLogRepository.save(new SagaLog(order.getId(), order.getCorrelationId(), from, to, step, details, true));
        order.setSagaState(to);
        orderRepository.save(order);
    }
}
```

### Correlation ID

Every event carries `correlationId` (set once when the saga starts). This string flows through all Kafka messages, logs, and database records — enabling distributed trace reconstruction.

---

## Transactional Outbox Pattern

### The Problem Without Outbox

```
❌ Dual-write race condition:
  1. UPDATE order SET sagaState = PAYMENT_PENDING;
  2. kafkaTemplate.send("order-created", ...);
  -- App crashes BETWEEN steps 1 and 2
  -- DB is updated, Kafka message never sent → downstream never triggered
```

### The Solution: Outbox Table

```java
// Both the business write AND the event record happen in ONE transaction
@Transactional
public Order startSaga(...) {
    Order order = orderRepository.save(new Order(...));              // (1) business write

    OutboxEvent outbox = new OutboxEvent(                            // (2) event record
        order.getId(), "Order", "OrderCreatedEvent", "order-created", json);
    outboxEventRepository.save(outbox);                              // same TX!

    // Both committed atomically — no partial state possible
}
```

### OutboxPublisher — Polling Relay

```java
@Service
public class OutboxPublisher {

    @Scheduled(fixedDelay = 500)    // every 500 ms
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository
            .findByPublishedFalseOrderByCreatedAtAsc(PageRequest.of(0, 50));

        for (OutboxEvent event : pending) {
            kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload());
            event.markPublished();          // sets published=true, publishedAt=now
            outboxEventRepository.save(event);
        }
    }
}
```

**Guarantees:** At-least-once delivery to Kafka — even if the app crashes, on restart the unpublished outbox entries are found and re-sent.

---

## Kafka Event Consumers

```java
@Component
public class PaymentEventConsumer {

    @KafkaListener(topics = "order-created", groupId = "payment-service")
    public void handle(String message) {
        OrderCreatedEvent event = objectMapper.readValue(message, OrderCreatedEvent.class);

        // 1. Check idempotency — skip if already processed
        if (idempotencyService.isAlreadyProcessed(event.getEventId(), "payment-service")) {
            log.warn("Duplicate order-created event {} ignored", event.getEventId());
            return;
        }

        // 2. Process payment (simulated — random success/failure)
        PaymentResultEvent result = paymentService.processPayment(event);

        // 3. Notify orchestrator (updates saga state in DB)
        orchestrator.onPaymentResult(result);

        // 4. Forward result to next Kafka topic for downstream consumers
        kafkaTemplate.send("payment-result", event.getOrderId(), json);

        // 5. Mark processed (REQUIRES_NEW — committed independently)
        idempotencyService.markProcessed(event.getEventId(), "payment-service");
    }
}
```

### Kafka Topic Chain

```
REST POST /api/orders
       │
       ▼
   order-created ──▶ PaymentEventConsumer
                           │
                           ▼
                     payment-result ──▶ InventoryEventConsumer
                                               │
                                               ▼
                                        inventory-result ──▶ ShippingEventConsumer
                                                                     │
                                                                     ▼
                                                               shipping-result
                                                             (orchestrator marks COMPLETED)
```

---

## Idempotency Service — At-Least-Once Safety

Kafka delivers at-least-once — the same message may arrive twice. The `IdempotencyService` prevents duplicate processing:

```java
@Service
public class IdempotencyService {

    // Check: has this (eventId, consumer) pair been handled?
    @Transactional(readOnly = true)
    public boolean isAlreadyProcessed(String eventId, String consumer) {
        return processedEventRepository.existsByEventIdAndConsumer(eventId, consumer);
    }

    // Record: mark as handled
    // REQUIRES_NEW: commits in its own transaction, visible even if caller rolls back
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessed(String eventId, String consumer) {
        if (!processedEventRepository.existsByEventIdAndConsumer(eventId, consumer)) {
            processedEventRepository.save(new ProcessedEvent(eventId, consumer));
        }
    }
}
```

**`Propagation.REQUIRES_NEW`** is critical here: even if the outer transaction fails, the idempotency record is still committed — preventing reprocessing on retry.

---

## Compensating Transactions

When any step fails, the orchestrator triggers compensation:

```java
private void compensate(Order order, String reason) {
    // 1. Transition to COMPENSATING state
    transition(order, order.getSagaState(), SagaState.COMPENSATING, "compensate", reason);

    // 2. Persist failure reason
    order.setFailureReason(reason);
    orderRepository.save(order);

    // 3. Publish OrderCancelledEvent via outbox (at-least-once)
    OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
        UUID.randomUUID().toString(),
        order.getId(),
        order.getCorrelationId(),
        reason
    );
    saveOutboxEvent(order.getId(), "OrderCancelledEvent", "order-cancelled", cancelledEvent);

    // 4. Transition to COMPENSATED
    transition(order, SagaState.COMPENSATING, SagaState.COMPENSATED, "compensate", "Done");
}
```

**What each service does when it receives `OrderCancelledEvent`:**
- **Payment service:** Refund the charge
- **Inventory service:** Release the reservation
- **Shipping service:** Cancel the shipment

---

## SagaLog — Observability

Every state transition writes a `SagaLog` entry:

```
orderId  | correlationId | fromState        | toState          | step          | details
---------|---------------|------------------|------------------|---------------|------------------
ord-001  | corr-abc-123  | STARTED          | PAYMENT_PENDING  | startSaga     | Payment step queued
ord-001  | corr-abc-123  | PAYMENT_PENDING  | PAYMENT_SUCCESS  | onPaymentResult | Payment txn=txn-789
ord-001  | corr-abc-123  | PAYMENT_SUCCESS  | INVENTORY_PENDING| onPaymentResult | Inventory step queued
ord-001  | corr-abc-123  | INVENTORY_PENDING| INVENTORY_FAILED | onInventoryResult | Out of stock
ord-001  | corr-abc-123  | INVENTORY_FAILED | COMPENSATING     | compensate    | Out of stock
ord-001  | corr-abc-123  | COMPENSATING     | COMPENSATED      | compensate    | Compensation complete
```

Query via H2 console or `GET /api/orders/{id}/saga-log`.

---

## API Reference

| Method | URL | Description |
|--------|-----|-------------|
| `POST` | `/api/orders` | Start a new saga |
| `GET` | `/api/orders` | List all orders with saga states |
| `GET` | `/api/orders/{id}` | Get order details + current saga state |
| `GET` | `/api/orders/{id}/saga-log` | Full state transition history |
| `GET` | `/h2-console` | H2 database console (JDBC: `jdbc:h2:mem:sagadb`) |
| `GET` | `/actuator/health` | Service health |

### cURL Examples

```bash
# Start a saga (happy path — random success/failure)
curl -s -X POST http://localhost:8110/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-001",
    "productId": "prod-456",
    "quantity": 2,
    "amount": 199.98
  }' | jq .

# Check saga state
curl -s http://localhost:8110/api/orders | jq .[].sagaState

# Get saga transition log for an order
curl -s http://localhost:8110/api/orders/{orderId}/saga-log | jq .

# List all orders grouped by state
curl -s http://localhost:8110/api/orders | jq 'group_by(.sagaState)'
```

---

## Running with Docker

```bash
# Start Kafka + Zookeeper
docker run -d --name zookeeper -p 2181:2181 confluentinc/cp-zookeeper:7.5.0 \
  -e ZOOKEEPER_CLIENT_PORT=2181

docker run -d --name kafka -p 9092:9092 confluentinc/cp-kafka:7.5.0 \
  -e KAFKA_ZOOKEEPER_CONNECT=localhost:2181 \
  -e KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://localhost:9092 \
  -e KAFKA_AUTO_CREATE_TOPICS_ENABLE=true

# Or use docker-compose if available in the project
# docker-compose up -d

# Run the Spring Boot app
cd 38-spring-saga-pattern
mvn spring-boot:run
```

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **Saga Pattern** | Breaks a distributed transaction into a sequence of local transactions; each step publishes an event; failures trigger compensating transactions |
| 2 | **Orchestration** | Central `OrderSagaOrchestrator` drives the state machine — knows the full workflow, easy to debug, single source of truth for saga state |
| 3 | **Choreography** | No central coordinator — services react to events autonomously; better for loose coupling but harder to trace |
| 4 | **SagaState enum** | All possible states modeled explicitly; Order entity stores current state inline; every transition is atomic via `@Transactional` |
| 5 | **Compensating transactions** | On failure, emit `OrderCancelledEvent`; downstream services reverse their work (refund, release inventory, cancel shipment) |
| 6 | **Correlation ID** | UUID generated at saga start; propagated through all events and logs — enables distributed trace reconstruction |
| 7 | **Transactional Outbox** | Write business data + outbox event in one DB transaction; poller publishes to Kafka → no lost messages on crash |
| 8 | **`OutboxPublisher`** | `@Scheduled(fixedDelay=500)` polls `published=false` rows, sends to Kafka, marks `published=true` — implements at-least-once delivery |
| 9 | **Idempotency** | `ProcessedEvent` table tracks `(eventId, consumer)` pairs; `Propagation.REQUIRES_NEW` commits deduplication record independently |
| 10 | **`Propagation.REQUIRES_NEW`** | Idempotency record committed in its own transaction — remains committed even if outer transaction rolls back |
| 11 | **SagaLog** | Every state transition writes a log row — provides full audit trail and debugging capability |
| 12 | **At-least-once vs exactly-once** | Kafka delivers at-least-once by default; idempotent consumers + outbox together achieve effective exactly-once semantics |
| 13 | **`@KafkaListener` groupId** | Each service uses its own `groupId` — ensures messages are processed exactly once per service type in a consumer group |
| 14 | **UUID primary keys** | Orders use `@GeneratedValue(strategy = GenerationType.UUID)` — safe for distributed ID generation across service instances |
