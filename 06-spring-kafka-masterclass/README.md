# 06 — Spring Boot Kafka Masterclass

## What Is This Project?

A comprehensive Spring Boot application demonstrating **production-grade Apache Kafka integration** through an e-commerce order processing domain. It covers the full spectrum from basic producer/consumer patterns to advanced topics like transactions, Kafka Streams aggregation, Avro schema registry, Dead Letter Queues, idempotent consumers, and consumer group rebalance handling.

## Why Does It Exist?

Most Kafka tutorials show a hello-world producer and consumer. Real production Kafka code deals with far harder problems:

| Production problem | Solution shown here |
|---|---|
| Duplicate message processing on crash/redelivery | `IdempotentConsumer` — Redis deduplication by message ID |
| Partial publish (crash mid-transaction) | `TransactionalOrderProducer` — Kafka transactions |
| Message poison pill crashing consumer loop | `RetryableConsumer` — retry + `DlqPublisher` |
| Schema evolution breaking consumers | `AvroOrderProducer` + Schema Registry |
| Need to aggregate/count events in real time | `OrderAggregationStream` — Kafka Streams |
| Partition rebalance causing in-flight messages to be lost | `RebalanceAwareConsumer` — `ConsumerRebalanceListener` |
| Ordering guarantees lost with multiple consumers | Message key routing to same partition |
| How to test Kafka without a broker | `@EmbeddedKafka` in tests |

## How Is It Implemented?

```
REST API (OrderController)
     │
     ├──► OrderProducer         → kafka:orders topic (JSON)
     ├──► TransactionalProducer → kafka:orders + kafka:notifications (atomic)
     ├──► AvroOrderProducer     → kafka:orders-avro topic (Avro + Schema Registry)
     └──► FanOutProducer        → sends same event to multiple topics
               │
               ▼
     Kafka Broker (3 partitions, key-based routing)
               │
     ┌─────────┼────────────────────┐
     ▼         ▼                    ▼
OrderConsumer  BatchOrderConsumer   IdempotentConsumer
PaymentConsumer RebalanceAwareConsumer RetryableConsumer → DlqPublisher
               │
               ▼
     OrderAggregationStream (KafkaStreams)
     → windowed count, status routing, KTable aggregation
```

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Kafka Concepts Covered](#kafka-concepts-covered)
   - [1. Producer — Async/Sync, Key, Headers](#1-producer--asyncsync-key-headers)
   - [2. Consumer — @KafkaListener, Manual ACK](#2-consumer--kafkalistener-manual-ack)
   - [3. Batch Consumer](#3-batch-consumer)
   - [4. Kafka Transactions — Exactly-Once](#4-kafka-transactions--exactly-once)
   - [5. Idempotent Consumer — Redis Deduplication](#5-idempotent-consumer--redis-deduplication)
   - [6. Dead Letter Queue](#6-dead-letter-queue)
   - [7. Retry Consumer](#7-retry-consumer)
   - [8. Avro + Schema Registry](#8-avro--schema-registry)
   - [9. Kafka Streams — Aggregation & Routing](#9-kafka-streams--aggregation--routing)
   - [10. Consumer Rebalance Listener](#10-consumer-rebalance-listener)
   - [11. Fan-Out Producer](#11-fan-out-producer)
   - [12. Log Compaction](#12-log-compaction)
4. [Topics Reference](#topics-reference)
5. [REST API Reference](#rest-api-reference)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Configuration](#configuration)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-kafka` | `KafkaTemplate`, `@KafkaListener`, Kafka Streams |
| `spring-kafka-test` | `@EmbeddedKafka`, `KafkaTestUtils` |
| `kafka-streams` | Topology API for stream processing |
| `kafka-avro-serializer` | Avro serialization with Schema Registry |
| `avro` | Avro schema + code generation |
| `spring-boot-starter-data-redis` | Redis for idempotency store |
| `spring-boot-starter-web` | REST API |
| `spring-boot-starter-data-jpa` | DLQ record persistence |
| `h2` | In-memory DB |

| Property | Value |
|---|---|
| **Port** | `8080` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Kafka** | `localhost:9092` |
| **Package** | `com.kafka.masterclass` |

---

## Project Structure

```
src/main/java/com/kafka/masterclass/
│
├── config/
│   ├── KafkaProducerConfig.java       # Producer factory, idempotent + transactional configs
│   ├── KafkaConsumerConfig.java       # Consumer factory, AckMode, error handlers
│   ├── KafkaAvroConfig.java           # Avro serializer factory, Schema Registry URL
│   ├── KafkaTopicConfig.java          # @Bean NewTopic declarations (auto-create)
│   └── RedisConfig.java               # Redis for idempotency store
│
├── producer/
│   ├── OrderProducer.java             # ★ Async/sync send, key, headers, callbacks
│   ├── TransactionalOrderProducer.java # Kafka transactions — atomic multi-topic publish
│   ├── AvroOrderProducer.java         # Avro schema + Schema Registry
│   ├── FanOutProducer.java            # Publish one event to multiple topics
│   └── CompactedTopicProducer.java    # Log compaction — key-based latest-value store
│
├── consumer/
│   ├── OrderConsumer.java             # ★ @KafkaListener, manual ACK, header injection
│   ├── BatchOrderConsumer.java        # List<ConsumerRecord> batch consumption
│   ├── PaymentConsumer.java           # Processes payment events
│   ├── IdempotentConsumer.java        # ★ Redis-backed exactly-once processing
│   ├── RebalanceAwareConsumer.java    # ConsumerRebalanceListener — safe partition handoff
│   └── RetryableConsumer.java         # Retry on failure → DLQ
│
├── streams/
│   └── OrderAggregationStream.java    # ★ KafkaStreams: filter, branch, aggregate, window
│
├── dlq/
│   ├── DeadLetterRecord.java          # JPA entity: failed message + error metadata
│   ├── DeadLetterRepository.java
│   └── DlqPublisher.java              # Publishes to -dlt (dead letter) topic
│
├── retry/
│   └── RetryableConsumer.java         # Exponential backoff retry
│
├── interceptor/
│   ├── AuditProducerInterceptor.java  # Logs every outgoing message
│   └── TracingConsumerInterceptor.java # Logs every incoming message
│
├── serialization/
│   └── JsonSerde.java                 # Custom Serde for KafkaStreams
│
├── scheduler/
│   └── OrderSimulator.java            # @Scheduled — produces test orders every 5s
│
├── health/
│   └── KafkaHealthIndicator.java      # Custom /actuator/health contributor
│
├── metrics/
│   └── KafkaMetricsService.java       # Micrometer: message rate, lag, error count
│
├── model/
│   ├── OrderEvent.java
│   ├── PaymentEvent.java
│   └── NotificationEvent.java
│
└── controller/
    └── OrderController.java           # REST trigger for all producer scenarios
```

---

## Kafka Concepts Covered

### 1. Producer — Async/Sync, Key, Headers

**File:** `producer/OrderProducer.java`

```java
// Message with key + custom headers
Message<OrderEvent> message = MessageBuilder
    .withPayload(order)
    .setHeader(KafkaHeaders.TOPIC,   ordersTopic)
    .setHeader(KafkaHeaders.KEY,     order.getOrderId())  // same key → same partition
    .setHeader("event-type",         "ORDER_CREATED")
    .setHeader("correlation-id",     UUID.randomUUID().toString())
    .build();

// Async send — highest throughput
CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(message);
future.whenComplete((result, ex) -> {
    if (ex != null) { log.error("Send failed: {}", ex.getMessage()); }
    else { log.info("offset={}", result.getRecordMetadata().offset()); }
});

// Sync send — use when caller needs confirmation before proceeding
SendResult<String, Object> result = kafkaTemplate.send(message).get(10, TimeUnit.SECONDS);
```

**Key routing rule:** All messages with the same key land on the same partition. Within a partition, messages are strictly ordered. Use `orderId` as key to keep all order events in sequence.

**Idempotent producer** (configured in `KafkaProducerConfig`): `enable.idempotence=true` prevents duplicates on retry. The broker deduplicates using `(ProducerID, SequenceNumber)`.

---

### 2. Consumer — `@KafkaListener`, Manual ACK

**File:** `consumer/OrderConsumer.java`

```java
@KafkaListener(
    topics           = "${app.kafka.topics.orders}",
    groupId          = "order-processor-group",
    containerFactory = "orderListenerContainerFactory"
)
public void consume(
        @Payload OrderEvent order,
        @Header(KafkaHeaders.RECEIVED_TOPIC)     String topic,
        @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
        @Header(KafkaHeaders.OFFSET)             long offset,
        @Header(KafkaHeaders.RECEIVED_KEY)       String key,
        Acknowledgment acknowledgment) {

    try {
        orderProcessingService.process(order);
        acknowledgment.acknowledge();   // commit offset ONLY on success
    } catch (Exception e) {
        log.error("Processing failed — will be redelivered: {}", e.getMessage());
        // Do NOT acknowledge — broker will redeliver on next poll
    }
}
```

**AckMode explained:**
- `RECORD` — auto-commit after each record (default) — can lose messages on crash
- `BATCH` — auto-commit after each poll batch
- `MANUAL_IMMEDIATE` — `acknowledgment.acknowledge()` commits the offset immediately
- `MANUAL` — commits are batched after the listener method returns

Use `MANUAL_IMMEDIATE` for at-least-once processing guarantees.

---

### 3. Batch Consumer

**File:** `consumer/BatchOrderConsumer.java`

```java
@KafkaListener(
    topics           = "${app.kafka.topics.orders}",
    groupId          = "batch-processor-group",
    containerFactory = "batchListenerContainerFactory"   // configured with batchListener=true
)
public void consumeBatch(
        List<ConsumerRecord<String, OrderEvent>> records,
        Acknowledgment acknowledgment) {

    log.info("[BATCH] Processing {} records", records.size());
    for (ConsumerRecord<String, OrderEvent> record : records) {
        process(record.value());
    }
    acknowledgment.acknowledge();  // one commit for the whole batch
}
```

**When to use batch:** Processing database inserts or API calls where bulk operations are more efficient than one-at-a-time.

---

### 4. Kafka Transactions — Exactly-Once

**File:** `producer/TransactionalOrderProducer.java`

```java
// executeInTransaction wraps begin/commit/rollback automatically
transactionalKafkaTemplate.executeInTransaction(ops -> {
    ops.send(ordersTopic,       order.getOrderId(), order);
    ops.send(notificationsTopic, userId, notification);
    // If any send fails, BOTH are rolled back
    // Consumers with isolation.level=read_committed won't see either message
    return null;
});
```

**Required producer config:**
```java
props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
props.put(ProducerConfig.TRANSACTIONAL_ID_CONFIG, "order-producer-tx-1");  // unique per instance
props.put(ProducerConfig.ACKS_CONFIG, "all");  // wait for all ISR replicas
```

**Required consumer config for read_committed:**
```java
props.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
```

---

### 5. Idempotent Consumer — Redis Deduplication

**File:** `consumer/IdempotentConsumer.java`

Kafka delivers messages at-least-once. When a consumer crashes after processing but before committing the offset, the broker redelivers. The idempotency pattern prevents double-processing:

```java
@KafkaListener(topics = "${app.kafka.topics.orders}", groupId = "idempotent-group")
public void consume(@Payload OrderEvent order, Acknowledgment ack) {
    String dedupKey = "kafka:processed:" + order.getMessageId();

    // SET NX EX — atomic: only set if key doesn't exist (Redis SET with NX flag)
    Boolean isNew = redisTemplate.opsForValue()
        .setIfAbsent(dedupKey, "1", Duration.ofSeconds(ttlSeconds));

    if (Boolean.FALSE.equals(isNew)) {
        log.info("[IDEMPOTENT] Skipping duplicate: {}", order.getMessageId());
        ack.acknowledge();   // still ack so offset advances
        return;
    }

    // Process only if not seen before
    processOrder(order);
    ack.acknowledge();
}
```

**Why TTL?** Memory is bounded. The TTL (24h default) exceeds the realistic redelivery window while preventing the Redis key from living forever.

---

### 6. Dead Letter Queue

**Files:** `dlq/DlqPublisher.java`, `dlq/DeadLetterRecord.java`

When a message fails all retries, it must not be silently dropped or block the consumer. It goes to a DLQ topic:

```java
// In RetryableConsumer — after max retries:
dlqPublisher.publishToDlq(record, exception);

// DlqPublisher:
public void publishToDlq(ConsumerRecord<String, OrderEvent> record, Exception cause) {
    // Publish to -dlt topic (Dead Letter Topic)
    kafkaTemplate.send(record.topic() + "-dlt", record.key(), record.value());

    // Also persist to DB for inspection/reprocessing
    deadLetterRepository.save(DeadLetterRecord.builder()
        .topic(record.topic())
        .partition(record.partition())
        .offset(record.offset())
        .messageKey(record.key())
        .payload(toJson(record.value()))
        .errorMessage(cause.getMessage())
        .failedAt(Instant.now())
        .build());
}
```

---

### 7. Retry Consumer

**File:** `retry/RetryableConsumer.java`

Spring Kafka's `DefaultErrorHandler` provides exponential backoff retry built in:

```java
// In KafkaConsumerConfig:
DefaultErrorHandler errorHandler = new DefaultErrorHandler(
    new DeadLetterPublishingRecoverer(kafkaTemplate,  // DLQ on failure
        (rec, ex) -> new TopicPartition(rec.topic() + "-dlt", rec.partition())),
    new ExponentialBackOffWithMaxRetries(3)            // 3 retries, exponential delay
);
errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
// ^ Don't retry deserialization errors — they will always fail

listenerContainerFactory.setCommonErrorHandler(errorHandler);
```

---

### 8. Avro + Schema Registry

**File:** `producer/AvroOrderProducer.java`, `config/KafkaAvroConfig.java`

Avro provides schema-based binary serialization. The Schema Registry enforces schema compatibility during evolution:

```java
// Producer config for Avro:
props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
props.put("schema.registry.url", "http://localhost:8081");
props.put("auto.register.schemas", true);  // register schema on first use

// Avro-generated class (from .avsc schema file):
OrderAvroEvent order = OrderAvroEvent.newBuilder()
    .setOrderId(UUID.randomUUID().toString())
    .setCustomerId("customer-1")
    .setTotalAmount(99.99)
    .build();

avroKafkaTemplate.send(avroOrdersTopic, order.getOrderId().toString(), order);
```

**Schema Registry:** Stores Avro schemas centrally. Producers register schema on first publish. Consumers fetch schema by ID embedded in the message. Ensures consumers can always deserialize — even after schema evolution (with BACKWARD/FORWARD compatibility).

---

### 9. Kafka Streams — Aggregation & Routing

**File:** `streams/OrderAggregationStream.java`

```java
@Bean
public KStream<String, OrderEvent> orderProcessingTopology(StreamsBuilder builder) {

    KStream<String, OrderEvent> orders = builder.stream(ordersTopic,
        Consumed.with(Serdes.String(), orderSerde));

    // Branch: route by status to different topics
    Map<String, KStream<String, OrderEvent>> branches = orders.split(Named.as("branch-"))
        .branch((k, v) -> v.getStatus() == OrderStatus.PENDING,   Branched.as("pending"))
        .branch((k, v) -> v.getStatus() == OrderStatus.CONFIRMED, Branched.as("confirmed"))
        .defaultBranch(Branched.as("other"));

    branches.get("branch-pending").to(pendingTopic);
    branches.get("branch-confirmed").to(confirmedTopic);

    // Aggregate: count orders per customerId in 1-minute tumbling windows
    orders
        .groupBy((key, value) -> value.getCustomerId(),
                 Grouped.with(Serdes.String(), orderSerde))
        .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(1)))
        .count(Materialized.as("order-count-store"))    // queryable state store
        .toStream()
        .to(aggregatedTopic, Produced.with(WindowedSerdes.timeWindowedSerdeFrom(String.class), Serdes.Long()));

    return orders;
}
```

**KTable for aggregation:**
```java
// Running total of order amounts per customer (KTable — like a materialised view)
KTable<String, Double> totalPerCustomer = orders
    .groupBy((key, order) -> order.getCustomerId(), ...)
    .aggregate(
        () -> 0.0,                                          // initializer
        (customerId, order, total) -> total + order.getAmount(),  // aggregator
        Materialized.as("customer-totals-store")
    );
```

---

### 10. Consumer Rebalance Listener

**File:** `consumer/RebalanceAwareConsumer.java`

When consumers join/leave the group, Kafka reassigns partitions. Without handling this, in-flight messages can be processed twice:

```java
@KafkaListener(topics = "${app.kafka.topics.orders}", groupId = "rebalance-aware-group")
public void consume(@Payload OrderEvent order, Acknowledgment ack,
                    Consumer<?, ?> consumer) { ... }

// Rebalance listener on the container factory:
listenerContainerFactory.getContainerProperties()
    .setConsumerRebalanceListener(new ConsumerRebalanceListener() {

    @Override
    public void onPartitionsRevoked(Collection<TopicPartition> partitions) {
        // Called BEFORE partitions are taken away
        // Commit any pending offsets and flush in-flight work NOW
        log.info("[REBALANCE] Partitions revoked: {}", partitions);
        commitPendingOffsets();
    }

    @Override
    public void onPartitionsAssigned(Collection<TopicPartition> partitions) {
        // Called AFTER new partitions are assigned
        // Reset consumer state for new partitions
        log.info("[REBALANCE] Partitions assigned: {}", partitions);
    }
});
```

---

### 11. Fan-Out Producer

**File:** `producer/FanOutProducer.java`

Publish one event to multiple topics — e.g., order placed → orders topic + audit topic + notification topic:

```java
public void fanOut(OrderEvent event) {
    List<String> topics = List.of(ordersTopic, auditTopic, notificationsTopic);
    List<CompletableFuture<SendResult<String, Object>>> futures = topics.stream()
        .map(topic -> kafkaTemplate.send(topic, event.getOrderId(), event))
        .toList();
    // Wait for all to complete
    CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
}
```

---

### 12. Log Compaction

**File:** `producer/CompactedTopicProducer.java`

Compacted topics retain only the latest value per key. Old versions are garbage-collected. Used as an event-sourced state store:

```java
// Topic config: cleanup.policy=compact
// Only the latest value per key is retained after compaction
kafkaTemplate.send("product-catalog-compacted",
    product.getId(),   // key — determines which record to keep
    product            // value — latest state
);

// To "delete" a record: send a tombstone (null value)
kafkaTemplate.send("product-catalog-compacted", product.getId(), null);
```

---

## Topics Reference

| Topic | Partitions | Purpose |
|---|---|---|
| `orders` | 3 | All order events |
| `orders-avro` | 3 | Avro-serialized order events |
| `orders-dlt` | 1 | Dead letter — failed order processing |
| `payments` | 3 | Payment events |
| `notifications` | 3 | Notification events |
| `order-aggregated` | 1 | Aggregated order counts (Streams output) |
| `order-pending` | 3 | Filtered: PENDING orders only |
| `order-confirmed` | 3 | Filtered: CONFIRMED orders only |
| `audit` | 1 | Audit trail |
| `product-catalog-compacted` | 3 | Log-compacted product state |

---

## REST API Reference

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/orders` | Send order via standard producer |
| `POST` | `/api/orders/transactional` | Send order + notification atomically |
| `POST` | `/api/orders/avro` | Send via Avro producer |
| `POST` | `/api/orders/fanout` | Fan-out to all topics |
| `GET` | `/api/orders/dlq` | List dead letter records |
| `POST` | `/api/orders/dlq/{id}/retry` | Re-publish a dead letter message |

---

## Running the Application

### Prerequisites
- Java 21+, Maven 3.6+
- **Kafka** running on `localhost:9092`
- **Redis** for idempotency store (optional — `@ConditionalOnBean`)

```bash
# Start Kafka + Zookeeper with Docker Compose
cd 06-spring-kafka-masterclass
docker-compose up -d

# Start the application
mvn spring-boot:run
```

---

## Running the Tests

Tests use `@EmbeddedKafka` — no Kafka installation needed:

```bash
mvn test
```

Test classes:
- `OrderProducerIntegrationTest.java` — verifies records land in the right topic+partition
- `OrderConsumerIntegrationTest.java` — verifies consumer processes records correctly
- `OrderStreamTopologyTest.java` — unit-tests Kafka Streams topology with `TopologyTestDriver`
- `OrderEndToEndTest.java` — full round-trip via REST API

---

## Configuration

```properties
spring.kafka.bootstrap-servers=localhost:9092

# Topics
app.kafka.topics.orders=orders
app.kafka.topics.notifications=notifications
app.kafka.topics.audit=audit
app.kafka.topics.order-aggregated=order-aggregated

# Producer
spring.kafka.producer.acks=all
spring.kafka.producer.retries=3
app.kafka.producer.idempotent=true

# Consumer
spring.kafka.consumer.group-id=order-processor-group
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.enable-auto-commit=false   # manual ack

# Schema Registry (for Avro)
spring.kafka.properties.schema.registry.url=http://localhost:8081

# Idempotency TTL
app.idempotency.ttl-seconds=86400
```

---

## Key Learning Points

| Concept | File to read |
|---|---|
| Async/sync send, message key, headers | `producer/OrderProducer.java` |
| Manual ACK, at-least-once delivery | `consumer/OrderConsumer.java` |
| Batch consumption | `consumer/BatchOrderConsumer.java` |
| Kafka transactions (multi-topic atomic send) | `producer/TransactionalOrderProducer.java` |
| Idempotent consumer with Redis | `consumer/IdempotentConsumer.java` |
| DLQ after max retries | `dlq/DlqPublisher.java` |
| Exponential retry + DLQ error handler | `config/KafkaConsumerConfig.java` |
| Avro + Schema Registry | `producer/AvroOrderProducer.java` |
| Kafka Streams filter/branch/aggregate | `streams/OrderAggregationStream.java` |
| Topology unit test (TopologyTestDriver) | `streams/OrderStreamTopologyTest.java` |
| Rebalance listener | `consumer/RebalanceAwareConsumer.java` |
| Log compaction | `producer/CompactedTopicProducer.java` |
