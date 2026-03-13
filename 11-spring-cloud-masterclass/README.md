# 11 — Spring Cloud Masterclass (AWS + Kubernetes + GitOps)

## What Is This Project?

A **production-grade Spring Boot 3.2 application** that demonstrates how to build a cloud-native
microservice backed by real AWS managed services — replicated locally via **LocalStack** so you
can develop and test without an AWS account.

The application is an **Order Management Service** that orchestrates:
- **S3** — store and retrieve PDF invoices
- **SQS** — asynchronous task queuing between services
- **SNS** — fan-out notifications to multiple subscribers
- **MSK (Kafka)** — domain event streaming via the Transactional Outbox pattern
- **RDS (PostgreSQL)** — durable order storage
- **ElastiCache (Redis)** — fast order lookups / caching
- **EKS** — container orchestration with Kubernetes
- **Terraform** — infrastructure as code for all AWS resources
- **ArgoCD + Kustomize** — GitOps continuous delivery

---

## Why Does It Exist?

| Common Problem | Solution Shown Here |
|---|---|
| "I don't want to pay for AWS while developing" | LocalStack Docker container emulates S3/SQS/SNS/more at `localhost:4566` |
| "Kafka publish and DB write must be atomic" | Transactional Outbox Pattern — write to `outbox_events` table in same DB transaction |
| "I need S3 client code that works locally AND in production" | `@Profile("!aws")` LocalStack beans vs `@Profile("aws")` real AWS beans in `AwsConfig.java` |
| "SQS messages can be lost if my app crashes mid-processing" | Visibility timeout + explicit delete-after-success pattern in `SqsMessageConsumer.java` |
| "Multiple services need to react to the same event" | SNS fan-out: publish once to a topic, multiple SQS queues subscribe independently |
| "How do I connect my app to AWS from EKS?" | IRSA (IAM Roles for Service Accounts) — no static credentials, pod gets a scoped IAM role |
| "How do I deploy to different environments consistently?" | Kustomize overlays (dev/staging/prod) + ArgoCD GitOps pipeline |
| "Infrastructure should be versioned and reproducible" | Terraform modules for VPC, EKS, RDS, ElastiCache, MSK, S3, SQS, SNS |

---

## How Is It Implemented?

```
HTTP Request
     │
     ▼
┌─────────────┐
│   REST API  │  (OrderController, AwsInfoController)
└──────┬──────┘
       │
       ▼
┌─────────────────────────────────────────────────────────────┐
│                     OrderService                            │
│  (orchestrates: JPA + Redis cache + Outbox + SQS + SNS + S3)│
└──────┬─────────────────┬────────────┬───────────┬──────────┘
       │                 │            │           │
       ▼                 ▼            ▼           ▼
  ┌─────────┐     ┌──────────┐  ┌─────────┐  ┌──────────┐
  │  JPA/   │     │  Outbox  │  │   SQS   │  │    S3    │
  │Postgres │     │  Service │  │Producer │  │ Storage  │
  └─────────┘     └────┬─────┘  └─────────┘  └──────────┘
                       │
                  ┌────▼──────┐
                  │  Outbox   │  @Scheduled relay (every 1s)
                  │  Relay    │──► Kafka (MSK) topic: orders
                  └───────────┘
                  
┌──────────────────────────────────────────────────┐
│  SqsMessageConsumer  (polls every 5s)            │
│  @Scheduled + long polling (20s wait)            │
│  process → delete on success                     │
│  leave in queue on failure → DLQ after N retries │
└──────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────┐
│  SNS Fan-out                                     │
│  SNS Topic (order-events)                        │
│   ├── SQS Queue (email-notifications)            │
│   ├── SQS Queue (inventory-updates)              │
│   └── Lambda / webhook subscriber               │
└──────────────────────────────────────────────────┘
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [AWS SDK v2 Client Configuration](#1-aws-sdk-v2-client-configuration)
   - [S3 — Object Storage](#2-s3--object-storage)
   - [S3 Presigned URLs](#3-s3-presigned-urls)
   - [SQS — Message Queuing](#4-sqs--message-queuing)
   - [SQS Consumer — Long Polling](#5-sqs-consumer--long-polling)
   - [SNS — Fan-out Notifications](#6-sns--fan-out-notifications)
   - [Transactional Outbox Pattern](#7-transactional-outbox-pattern)
   - [Kafka + Outbox Relay](#8-kafka--outbox-relay)
   - [Redis Caching](#9-redis-caching)
   - [Custom Health Indicators](#10-custom-health-indicators)
   - [Micrometer Metrics](#11-micrometer-metrics)
   - [LocalStack Initializer](#12-localstack-initializer)
   - [IRSA — Pod IAM Roles on EKS](#13-irsa--pod-iam-roles-on-eks)
   - [Kustomize + ArgoCD GitOps](#14-kustomize--argocd-gitops)
   - [Terraform Infrastructure](#15-terraform-infrastructure)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Running the Tests](#running-the-tests)
7. [Configuration Reference](#configuration-reference)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| Spring Boot | 3.2.3 | Application framework |
| Spring Data JPA | 3.2.3 | ORM layer (maps to AWS RDS PostgreSQL) |
| Spring Data Redis | 3.2.3 | Cache layer (maps to AWS ElastiCache) |
| Spring Kafka | 3.2.3 | Kafka producer/consumer (maps to AWS MSK) |
| AWS SDK v2 BOM | 2.25.16 | S3, SQS, SNS Java SDK |
| Micrometer + Actuator | 3.2.3 | Metrics, health, Prometheus endpoint |
| LocalStack | 3.x (Docker) | Emulates AWS services locally |
| PostgreSQL | 15 | Relational database (JPA entities) |
| Redis | 7 | Caching and session storage |
| Kafka | 3.6 | Event streaming |
| Testcontainers | 1.19.7 | Integration tests with real containers |
| Terraform | 1.7+ | Infrastructure as Code (AWS resources) |
| Kustomize | 5.x | Kubernetes manifest overlays |
| ArgoCD | 2.x | GitOps CD controller |
| Java | 21 | LTS runtime |

---

## Project Structure

```
11-spring-cloud-masterclass/
├── src/
│   ├── main/java/com/cloud/masterclass/
│   │   ├── CloudMasterclassApplication.java     # Entry point; @EnableScheduling, @EnableCaching
│   │   ├── config/
│   │   │   ├── AwsConfig.java                   # AWS SDK v2 beans — LocalStack vs real AWS profiles
│   │   │   ├── KafkaConfig.java                 # Kafka producer factory, topic definitions
│   │   │   ├── RedisConfig.java                 # RedisTemplate, RedisCacheManager config
│   │   │   └── LocalStackInitializer.java       # Creates S3/SQS/SNS resources at startup (non-aws profile)
│   │   ├── controller/
│   │   │   ├── OrderController.java             # CRUD REST endpoints for orders
│   │   │   └── AwsInfoController.java           # /api/v1/aws/info — runtime service info
│   │   ├── service/
│   │   │   └── OrderService.java                # Core business logic; orchestrates all AWS services
│   │   ├── storage/
│   │   │   └── S3StorageService.java            # S3 upload/download/presign/list/delete/copy
│   │   ├── messaging/
│   │   │   ├── SqsMessageProducer.java          # SQS send with message attributes + batch
│   │   │   ├── SqsMessageConsumer.java          # SQS poll (long polling), process, delete/DLQ
│   │   │   ├── SnsNotificationService.java      # SNS publish with filter attributes
│   │   │   ├── KafkaOrderProducer.java          # Direct Kafka publish (bypassed by Outbox)
│   │   │   └── KafkaOrderConsumer.java          # @KafkaListener for orders topic
│   │   ├── outbox/
│   │   │   ├── OutboxEvent.java                 # @Entity — outbox table row
│   │   │   ├── OutboxEventRepository.java       # JPA repo; findPendingEvents(), countByStatus()
│   │   │   ├── OutboxService.java               # Writes outbox row within caller's @Transactional
│   │   │   └── OutboxRelay.java                 # @Scheduled relay → Kafka; retry + failure tracking
│   │   ├── health/
│   │   │   ├── S3HealthIndicator.java           # Custom health: /actuator/health/s3
│   │   │   └── SqsHealthIndicator.java          # Custom health: /actuator/health/sqs
│   │   ├── model/
│   │   │   ├── Order.java                       # JPA entity with @CreatedDate/@LastModifiedDate
│   │   │   └── OrderStatus.java                 # PENDING/CONFIRMED/SHIPPED/DELIVERED/CANCELLED
│   │   ├── dto/
│   │   │   └── OrderDto.java                    # Request/Response inner records
│   │   ├── event/
│   │   │   └── OrderEvent.java                  # Domain event (serialized to Kafka / SQS / SNS)
│   │   ├── repository/
│   │   │   └── OrderRepository.java             # JpaRepository; findByCustomerId, findByStatus
│   │   └── exception/
│   │       ├── GlobalExceptionHandler.java      # @RestControllerAdvice — RFC 7807 ProblemDetail
│   │       └── OrderNotFoundException.java      # 404 mapped by GlobalExceptionHandler
│   ├── main/resources/
│   │   ├── application.yml                      # Base config (defaults to LocalStack)
│   │   ├── application-docker.yml               # Docker Compose overrides
│   │   └── application-aws.yml                  # Real AWS (EKS) overrides
│   └── test/
│       ├── config/TestAwsConfig.java            # Testcontainers LocalStack override
│       ├── controller/OrderControllerTest.java  # @WebMvcTest with Mockito
│       ├── integration/OrderIntegrationTest.java # Full stack with Testcontainers
│       └── service/OrderServiceTest.java        # Unit tests
├── docker-compose.yml                           # Full local stack (app+DB+Redis+Kafka+LocalStack)
├── Dockerfile                                   # Multi-stage; layered JAR
├── k8s/
│   ├── base/                                    # Base Kustomize manifests
│   └── overlays/
│       ├── dev/                                 # Dev namespace overrides
│       ├── staging/                             # Staging overrides
│       └── prod/                               # Production replicas + resource limits
├── argocd/
│   ├── app-project.yaml                        # ArgoCD AppProject (namespace + repo restrictions)
│   ├── application-dev.yaml                    # ArgoCD Application pointing to overlays/dev
│   ├── application-staging.yaml
│   └── application-prod.yaml
└── terraform/
    ├── environments/
    │   ├── dev/                                 # Terraform vars for dev
    │   └── prod/                               # Terraform vars for prod
    └── modules/
        ├── eks/                                 # EKS cluster + node groups
        ├── rds/                                 # RDS PostgreSQL
        ├── elasticache/                         # Redis cluster
        ├── msk/                                 # MSK Kafka
        ├── s3/                                  # S3 bucket + encryption + lifecycle
        ├── sqs/                                 # SQS queues + DLQs
        └── sns/                                 # SNS topics + subscriptions
```

---

## Core Concepts

### 1. AWS SDK v2 Client Configuration

The key design in `AwsConfig.java` is **two sets of beans, selected by Spring profile**:

```java
// ── LocalStack bean (all profiles EXCEPT "aws") ──────────────────────────
@Bean
@Profile("!aws")   // dev, docker, test
public S3Client localS3Client(
        @Value("${localstack.endpoint:http://localhost:4566}") String endpoint,
        @Value("${localstack.access-key:test}") String accessKey,
        @Value("${localstack.secret-key:test}") String secretKey) {
    return S3Client.builder()
            .endpointOverride(URI.create(endpoint))       // redirect to LocalStack
            .region(Region.of(awsRegion))
            .credentialsProvider(
                StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKey, secretKey)))
            .forcePathStyle(true)    // REQUIRED for LocalStack S3 — uses path-style URLs
            .build();
}

// ── Real AWS bean (only "aws" profile — EKS production) ──────────────────
@Bean
@Profile("aws")
public S3Client awsS3Client() {
    return S3Client.builder()
            .region(Region.of(awsRegion))
            .credentialsProvider(DefaultCredentialsProvider.create())  // IRSA / instance role
            .build();
}
```

**`forcePathStyle(true)`** — LocalStack doesn't support virtual-hosted-style URLs
(`bucket.localhost:4566`). Path-style URLs (`localhost:4566/bucket/key`) work with LocalStack.

**DefaultCredentialsProvider chain** (used in production on EKS):
1. `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` environment variables
2. Java system properties
3. `~/.aws/credentials` profile file
4. ECS task role endpoint
5. **IRSA (IAM Roles for Service Accounts)** — pod gets a scoped IAM role token via mounted
   service account token + OIDC → zero static credentials in production

---

### 2. S3 — Object Storage

`S3StorageService.java` covers every common S3 operation:

```java
// Upload bytes (e.g. PDF invoice)
public String uploadFile(String key, byte[] data, String contentType) {
    PutObjectRequest request = PutObjectRequest.builder()
            .bucket(bucketName)
            .key(key)                                          // path within bucket
            .contentType(contentType)
            .contentLength((long) data.length)
            .serverSideEncryption(ServerSideEncryption.AES256) // SSE-S3 encryption
            .build();

    s3Client.putObject(request, RequestBody.fromBytes(data));
    return key;
}

// Upload from InputStream — avoids loading large files into memory
public String uploadStream(String key, InputStream inputStream, long contentLength, String contentType) {
    s3Client.putObject(request, RequestBody.fromInputStream(inputStream, contentLength));
    return key;
}

// Download bytes
public byte[] downloadFile(String key) {
    try (ResponseInputStream<GetObjectResponse> response = s3Client.getObject(request)) {
        return response.readAllBytes();
    }
}

// List objects under a prefix
public List<String> listObjects(String prefix) {
    // prefix = "orders/order-123/" → all files for that order
    return s3Client.listObjectsV2(request).contents()
            .stream().map(S3Object::key).toList();
}

// Copy within bucket (archiving, reorganization)
public void copyObject(String sourceKey, String destinationKey) {
    s3Client.copyObject(CopyObjectRequest.builder()
            .sourceBucket(bucketName).sourceKey(sourceKey)
            .destinationBucket(bucketName).destinationKey(destinationKey)
            .build());
}

// S3 key convention — consistent object paths
public static String invoiceKey(String orderReference) {
    return "orders/" + orderReference + "/invoice.pdf";
}
```

**Production S3 best practices** (set by Terraform, not in code):
- **Block Public Access** — bucket is private; never expose directly
- **SSE-KMS** — server-side encryption with AWS KMS for regulated data
- **Versioning** — enable for compliance; `deleteObject` creates a delete marker, data is recoverable
- **Lifecycle policy** — auto-transition to Glacier after 90 days, expire after 365 days
- **IRSA IAM policy** — only the app's service account role has `s3:PutObject`/`s3:GetObject` on this bucket

---

### 3. S3 Presigned URLs

Instead of downloading files through your application server (bandwidth cost + bottleneck),
generate a **time-limited URL** and redirect the client to S3 directly:

```java
public URL generatePresignedDownloadUrl(String key) {
    GetObjectRequest getObjectRequest = GetObjectRequest.builder()
            .bucket(bucketName).key(key).build();

    GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(presignedUrlExpiryMinutes))  // default 15 min
            .getObjectRequest(getObjectRequest)
            .build();

    PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(presignRequest);
    return presigned.url();  // e.g. https://bucket.s3.amazonaws.com/key?X-Amz-Signature=...
}
```

**When to use presigned URLs:**
- Frontend downloads invoices, reports, large files
- Sharing files securely without exposing credentials
- Reducing app server bandwidth/memory for large files
- Mobile clients uploading directly to S3 (presigned PUT URLs)

**Expiry guidance:**
- Downloads: 15–60 minutes is typical
- Uploads: 5–15 minutes to limit exposure if URL leaks
- Never use in emails — URL may be clicked days later; use a fresh URL on redirect

---

### 4. SQS — Message Queuing

`SqsMessageProducer.java` demonstrates sending messages with **message attributes**:

```java
public String sendOrderEvent(OrderEvent event) {
    String messageBody = objectMapper.writeValueAsString(event);

    SendMessageRequest request = SendMessageRequest.builder()
            .queueUrl(orderQueueUrl)
            .messageBody(messageBody)
            // Message attributes — consumers can filter on these WITHOUT deserialising body
            .messageAttributes(Map.of(
                "eventType", MessageAttributeValue.builder()
                        .dataType("String")
                        .stringValue(event.getEventType())
                        .build(),
                "customerId", MessageAttributeValue.builder()
                        .dataType("String")
                        .stringValue(event.getCustomerId())
                        .build()
            ))
            .delaySeconds(0)   // can be up to 900 seconds for delayed processing
            .build();

    SendMessageResponse response = sqsClient.sendMessage(request);
    return response.messageId();
}
```

**SQS key concepts:**

| Concept | Value | Explanation |
|---|---|---|
| Visibility timeout | 30 seconds | Message hidden from other consumers while being processed |
| Message retention | 7 days | How long SQS keeps unprocessed messages |
| Max message size | 256 KB | Larger payloads → store in S3, send S3 key via SQS |
| FIFO queue | Optional | Exactly-once delivery, 300 TPS limit (3000 with batching) |
| Standard queue | Default | At-least-once delivery, nearly unlimited TPS |
| Dead-Letter Queue | Configured in Terraform | Messages moved here after `maxReceiveCount` failures |

**SQS vs Kafka:**
- SQS: managed, zero infrastructure, good for fire-and-forget task queuing
- Kafka: ordered within partitions, replayable, long retention — better for event sourcing

---

### 5. SQS Consumer — Long Polling

`SqsMessageConsumer.java` uses `@Scheduled` + **long polling** to efficiently consume messages:

```java
@Scheduled(fixedDelayString = "${aws.sqs.poll-interval-ms:5000}")
public void pollOrderQueue() {
    if (!pollingEnabled) return;

    ReceiveMessageRequest receiveRequest = ReceiveMessageRequest.builder()
            .queueUrl(orderQueueUrl)
            .maxNumberOfMessages(10)         // SQS maximum per call
            .waitTimeSeconds(20)             // ← Long polling: wait up to 20s for messages
            .messageAttributeNames("All")   // receive message attributes too
            .build();

    List<Message> messages = sqsClient.receiveMessage(receiveRequest).messages();

    for (Message message : messages) {
        processMessage(message);
    }
}

private void processMessage(Message message) {
    String receiptHandle = message.receiptHandle();
    try {
        OrderEvent event = objectMapper.readValue(message.body(), OrderEvent.class);
        handleOrderEvent(event, message.messageId());

        // ✅ SUCCESS — explicitly delete message so it isn't redelivered
        sqsClient.deleteMessage(DeleteMessageRequest.builder()
                .queueUrl(orderQueueUrl)
                .receiptHandle(receiptHandle)   // receipt handle is the "lock token"
                .build());
        sqsProcessedCounter.increment();

    } catch (Exception e) {
        sqsErrorCounter.increment();
        // ❌ DON'T delete — message becomes visible again after visibility timeout
        // After maxReceiveCount (e.g. 5) failures, SQS automatically moves to DLQ
        log.error("Processing failed for messageId={}: {}", message.messageId(), e.getMessage());
    }
}
```

**Long polling** (`waitTimeSeconds=20`) reduces:
- Empty ReceiveMessage responses (no messages available)
- API calls and costs (charged per request)
- CPU usage from tight polling loops

**At-least-once delivery** — idempotent processing is required:
- Check if event was already processed (e.g., `eventId` in Redis `SET NX` or DB unique constraint)
- DLQ: configure `maxReceiveCount=5` in Terraform — failed messages are inspected/replayed manually

---

### 6. SNS — Fan-out Notifications

`SnsNotificationService.java` publishes to an SNS topic with **message attributes for filtering**:

```java
public String publishOrderEvent(OrderEvent event) {
    String messageBody = objectMapper.writeValueAsString(event);

    PublishRequest request = PublishRequest.builder()
            .topicArn(orderEventsTopicArn)
            .message(messageBody)
            .subject("Order Event: " + event.getEventType())
            // Message attributes enable subscription filter policies
            .messageAttributes(Map.of(
                "eventType", MessageAttributeValue.builder()
                        .dataType("String")
                        .stringValue(event.getEventType())
                        .build(),
                "orderStatus", MessageAttributeValue.builder()
                        .dataType("String")
                        .stringValue(event.getStatus().name())
                        .build()
            ))
            .build();

    PublishResponse response = snsClient.publish(request);
    return response.messageId();
}
```

**SNS Fan-out architecture:**
```
OrderService.publishOrderEvent()
      │
      ▼
SNS Topic: order-events (arn:aws:sns:us-east-1:123456:order-events)
      │
  ┌───┴────────────────────────────────────────────┐
  │                                                │
  ▼                                                ▼
SQS Queue: email-notifications               SQS Queue: inventory-updates
(filter: eventType = ORDER_CREATED)          (filter: eventType = ORDER_STATUS_CHANGED)
      │                                                │
Lambda: send confirmation email              Lambda: update stock levels in ERP
```

**Subscription filter policy** (configured in Terraform):
```json
{ "eventType": ["ORDER_CREATED", "ORDER_STATUS_CHANGED"] }
```
Each subscriber only receives events matching their filter — no code changes needed.

**CreateTopic is idempotent** — calling `snsClient.createTopic(name)` returns the existing ARN if
the topic already exists; safe to call at startup.

---

### 7. Transactional Outbox Pattern

The **dual-write problem**: if you save to the DB and then publish to Kafka, a crash between
the two leaves them inconsistent (order saved but event never sent, or vice versa).

The **Transactional Outbox** solves this by writing the event to a DB table in the **same
transaction** as the entity:

```java
// OrderService.java — inside @Transactional
public OrderDto.Response createOrder(OrderDto.CreateRequest request) {
    // Step 1: Save the order
    Order order = orderRepository.save(newOrder);     // persists to 'orders' table

    // Step 2: Write outbox event IN THE SAME TRANSACTION
    OrderEvent event = buildOrderEvent(order);
    outboxService.saveEvent(event);                   // persists to 'outbox_events' table

    // Both committed atomically — or both rolled back
    // The outbox relay publishes to Kafka asynchronously
}
```

```java
// OutboxService.java — writes within caller's @Transactional
public OutboxEvent saveEvent(OrderEvent orderEvent) {
    String payload = objectMapper.writeValueAsString(orderEvent);
    OutboxEvent outboxEvent = OutboxEvent.builder()
            .eventId(orderEvent.getEventId())
            .aggregateType("Order")
            .aggregateId(orderEvent.getOrderReference())
            .eventType(orderEvent.getEventType())
            .payload(payload)
            .topic(KafkaConfig.ORDERS_TOPIC)
            .build();
    return outboxRepository.save(outboxEvent);
}
```

**Outbox table schema:**
```sql
CREATE TABLE outbox_events (
    id           BIGSERIAL PRIMARY KEY,
    event_id     UUID UNIQUE NOT NULL,     -- idempotency key for Kafka consumer
    aggregate_type VARCHAR(100),           -- "Order"
    aggregate_id   VARCHAR(255),           -- orderReference
    event_type     VARCHAR(100),           -- "ORDER_CREATED"
    payload        TEXT NOT NULL,          -- JSON event body
    topic          VARCHAR(255),           -- Kafka topic
    status         VARCHAR(20) DEFAULT 'PENDING',   -- PENDING / PUBLISHED / FAILED
    retry_count    INT DEFAULT 0,
    created_at     TIMESTAMPTZ DEFAULT NOW(),
    published_at   TIMESTAMPTZ
);
```

---

### 8. Kafka + Outbox Relay

`OutboxRelay.java` polls the `outbox_events` table every second and publishes PENDING events:

```java
@Component
@ConditionalOnProperty(name = "app.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    @Scheduled(fixedDelay = 1000)  // poll every 1 second
    public void relay() {
        List<OutboxEvent> pending = outboxRepository.findPendingEvents();
        if (pending.isEmpty()) return;
        pending.forEach(this::publishEvent);
    }

    @Transactional   // each event in its own transaction
    public void publishEvent(OutboxEvent outboxEvent) {
        try {
            OrderEvent orderEvent = objectMapper.readValue(outboxEvent.getPayload(), OrderEvent.class);

            // Use eventId as Kafka key — ensures ordering for same order within a partition
            kafkaTemplate.send(outboxEvent.getTopic(), outboxEvent.getEventId(), orderEvent)
                    .whenComplete((result, ex) -> { /* log partition + offset */ });

            outboxEvent.markPublished();      // status → PUBLISHED, publishedAt = now()
            outboxRepository.save(outboxEvent);
            publishedCounter.increment();

        } catch (Exception e) {
            outboxEvent.incrementRetryCount();
            if (outboxEvent.getRetryCount() >= MAX_RETRIES) {
                outboxEvent.markFailed();     // status → FAILED; triggers alert
                failedCounter.increment();
            }
            outboxRepository.save(outboxEvent);
        }
    }
}
```

**Scaling concern** — with multiple app pods, multiple relays run simultaneously.
Production fix: use `SELECT ... FOR UPDATE SKIP LOCKED` in the `findPendingEvents()` query
so each relay grabs a distinct batch:
```sql
SELECT * FROM outbox_events WHERE status = 'PENDING'
ORDER BY created_at ASC LIMIT 50
FOR UPDATE SKIP LOCKED;   -- skip rows locked by other pods
```

**Outbox Gauge** — alerts when pending events grow:
```java
Gauge.builder("outbox.events.pending",
              outboxRepository, r -> r.countByStatus(OutboxEvent.Status.PENDING))
     .description("Outbox events waiting to be published")
     .register(meterRegistry);
```

---

### 9. Redis Caching

`OrderService.java` uses Spring Cache annotations backed by Redis:

```java
@Cacheable(value = "orders", key = "#orderReference")
@Transactional(readOnly = true)
public OrderDto.Response getOrder(String orderReference) {
    return orderRepository.findByOrderReference(orderReference)
            .map(this::toResponse)
            .orElseThrow(() -> new OrderNotFoundException(orderReference));
}

@CachePut(value = "orders", key = "#result.orderReference")
@Transactional
public OrderDto.Response updateOrderStatus(String orderReference, OrderStatus newStatus) {
    // updates DB + publishes SNS notification
    // @CachePut refreshes the cache entry with the updated order
}

@CacheEvict(value = "orders", key = "#orderReference")
@Transactional
public void cancelOrder(String orderReference) {
    // removes cache entry when order is cancelled
}
```

Redis cache config in `RedisConfig.java`:
- **TTL**: 10 minutes for order entries
- **Serializer**: `GenericJackson2JsonRedisSerializer` — human-readable JSON in Redis
- **Key prefix**: `orders::` — consistent namespace

---

### 10. Custom Health Indicators

Spring Boot exposes `/actuator/health` with a composite status. `S3HealthIndicator.java` and
`SqsHealthIndicator.java` add AWS connectivity to that report:

```java
@Component("s3")    // name determines the key in /actuator/health response
public class S3HealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        try {
            HeadBucketResponse response = s3Client.headBucket(
                    HeadBucketRequest.builder().bucket(bucketName).build());
            return Health.up()
                    .withDetail("bucket", bucketName)
                    .withDetail("region", response.bucketRegion())
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("bucket", bucketName)
                    .withException(e)
                    .build();
        }
    }
}
```

**Health response at `/actuator/health`:**
```json
{
  "status": "UP",
  "components": {
    "s3":   { "status": "UP", "details": { "bucket": "cloud-masterclass-orders" } },
    "sqs":  { "status": "UP", "details": { "queue": "order-processing-queue" } },
    "db":   { "status": "UP" },
    "redis": { "status": "UP" }
  }
}
```

Kubernetes liveness/readiness probes point to `/actuator/health/liveness` and
`/actuator/health/readiness` respectively.

---

### 11. Micrometer Metrics

The project instruments key operations with counters and timers for Prometheus → Grafana:

```java
// Counter — track events
this.ordersCreatedCounter = Counter.builder("orders.created")
        .description("Total number of orders created")
        .register(meterRegistry);

// Timer — measure duration
this.orderCreateTimer = Timer.builder("orders.create.duration")
        .description("Time to create an order (DB + outbox + SQS)")
        .register(meterRegistry);

// Gauge — live reading from a source
Gauge.builder("outbox.events.pending",
              outboxRepository, r -> r.countByStatus(Status.PENDING))
     .register(meterRegistry);

// Usage in business logic
public OrderDto.Response createOrder(OrderDto.CreateRequest request) {
    return orderCreateTimer.record(() -> {
        // ... business logic
        ordersCreatedCounter.increment();
        return toResponse(saved);
    });
}
```

All metrics exposed at `/actuator/prometheus` and scraped by Prometheus every 15 seconds.

---

### 12. LocalStack Initializer

`LocalStackInitializer.java` ensures all required AWS resources exist when the app starts in
non-production environments:

```java
@Configuration
@Profile("!aws")   // only in local / docker / test — NOT in real AWS
public class LocalStackInitializer {

    @PostConstruct
    public void initializeLocalStackResources() {
        createS3BucketIfNotExists();
        createSqsQueueIfNotExists(orderQueueName);
        createSqsQueueIfNotExists(notificationQueueName);
        createSnsTopicIfNotExists(orderEventsTopicName);
        createSnsTopicIfNotExists(alertsTopicName);
    }

    private void createSqsQueueIfNotExists(String queueName) {
        try {
            sqsClient.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build());
        } catch (QueueDoesNotExistException e) {
            sqsClient.createQueue(CreateQueueRequest.builder()
                    .queueName(queueName)
                    .attributes(Map.of(
                        QueueAttributeName.VISIBILITY_TIMEOUT, "30",
                        QueueAttributeName.MESSAGE_RETENTION_PERIOD, "604800"   // 7 days
                    ))
                    .build());
        }
    }
}
```

In **production (AWS profile)**, resources are created by **Terraform before deployment** —
`LocalStackInitializer` is not activated.

---

### 13. IRSA — Pod IAM Roles on EKS

**IRSA (IAM Roles for Service Accounts)** allows pods to assume IAM roles without static
credentials. Flow:

```
EKS Pod
  │
  │  Mounts: projected service account token (OIDC token)
  │
  ▼
AWS STS ──► AssumeRoleWithWebIdentity
  │
  ▼
Temporary IAM credentials (rotated automatically every 15 min)
  │
  ▼
DefaultCredentialsProvider picks up credentials
  │
  ▼
S3 / SQS / SNS API calls succeed with scoped permissions
```

Kubernetes ServiceAccount annotation:
```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: cloud-masterclass
  annotations:
    eks.amazonaws.com/role-arn: arn:aws:iam::123456789012:role/cloud-masterclass-role
```

IAM Role trust policy (Terraform):
```json
{
  "Effect": "Allow",
  "Principal": {
    "Federated": "arn:aws:iam::123456789012:oidc-provider/oidc.eks.us-east-1.amazonaws.com/..."
  },
  "Action": "sts:AssumeRoleWithWebIdentity",
  "Condition": {
    "StringEquals": {
      "oidc:sub": "system:serviceaccount:default:cloud-masterclass"
    }
  }
}
```

---

### 14. Kustomize + ArgoCD GitOps

**Kustomize** overlays allow you to maintain one set of base manifests and patch per-environment:

```
k8s/
├── base/
│   ├── deployment.yaml          # image: cloud-masterclass:latest
│   ├── service.yaml
│   ├── configmap.yaml
│   └── kustomization.yaml       # lists base resources
└── overlays/
    ├── dev/
    │   └── kustomization.yaml   # patches: replicas=1, SPRING_PROFILES_ACTIVE=docker
    ├── staging/
    │   └── kustomization.yaml   # patches: replicas=2, resource limits
    └── prod/
        └── kustomization.yaml   # patches: replicas=3, HPA, PodDisruptionBudget
```

**ArgoCD Application** (GitOps):
```yaml
# argocd/application-prod.yaml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: cloud-masterclass-prod
  namespace: argocd
spec:
  project: cloud-masterclass
  source:
    repoURL: https://gitlab.com/yourorg/spring-cloud-masterclass.git
    targetRevision: main
    path: k8s/overlays/prod
  destination:
    server: https://kubernetes.default.svc
    namespace: prod
  syncPolicy:
    automated:
      prune: true       # delete resources removed from Git
      selfHeal: true    # revert manual kubectl changes
```

**GitOps workflow:**
1. Developer pushes code → GitLab CI builds image, pushes to ECR, updates image tag in Git
2. ArgoCD detects Git change → automatically syncs Kubernetes cluster
3. No direct `kubectl apply` in production — all changes go through Git

---

### 15. Terraform Infrastructure

```
terraform/modules/
├── s3/main.tf           # Bucket + versioning + lifecycle + SSE-KMS + IRSA policy
├── sqs/main.tf          # Standard queue + DLQ + redrive policy + FIFO option
├── sns/main.tf          # Topics + subscription filter policies
├── rds/main.tf          # PostgreSQL Multi-AZ + parameter group + subnet group
├── elasticache/main.tf  # Redis cluster mode + automatic failover
├── msk/main.tf          # Kafka 3.6 + broker sizing + TLS in-transit
└── eks/main.tf          # Cluster + managed node groups + OIDC provider (for IRSA)
```

Usage:
```bash
cd terraform/environments/dev
terraform init
terraform plan
terraform apply
```

Outputs include: RDS endpoint, ElastiCache endpoint, MSK bootstrap servers,
S3 bucket name, SQS queue URLs, SNS topic ARNs — fed as env vars into the app.

---

## REST API Reference

### Orders

| Method | Endpoint | Description | Request Body | Response |
|---|---|---|---|---|
| `POST` | `/api/v1/orders` | Create a new order | `OrderDto.CreateRequest` | `201 Created` + `OrderDto.Response` + `Location` header |
| `GET` | `/api/v1/orders` | List orders (paginated) | — | `200 OK` + `Page<OrderDto.Response>` |
| `GET` | `/api/v1/orders/{ref}` | Get order by reference | — | `200 OK` + `OrderDto.Response` |
| `PATCH` | `/api/v1/orders/{ref}/status` | Update order status | `{"status": "SHIPPED"}` | `200 OK` + updated order |
| `POST` | `/api/v1/orders/{ref}/invoice` | Upload invoice PDF | Multipart file | `200 OK` + `{"s3Key": "..."}` |
| `GET` | `/api/v1/orders/{ref}/invoice/download-url` | Generate presigned URL | — | `200 OK` + `{"downloadUrl": "..."}` |
| `DELETE` | `/api/v1/orders/{ref}` | Cancel order | — | `204 No Content` |

**Query parameters for GET /orders:**

| Parameter | Default | Description |
|---|---|---|
| `page` | `0` | Page number (0-based) |
| `size` | `20` | Items per page |
| `sortBy` | `createdAt` | Field to sort by |
| `sortDir` | `desc` | `asc` or `desc` |
| `status` | — | Filter by `OrderStatus` |
| `customerId` | — | Filter by customer |

### AWS Info

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/aws/info` | Current AWS config (endpoint, bucket, queue URLs) |
| `POST` | `/api/v1/aws/test/s3` | Upload test file to S3 |
| `POST` | `/api/v1/aws/test/sqs` | Send test message to SQS |
| `POST` | `/api/v1/aws/test/sns` | Publish test event to SNS |

### Create Order Request

```json
{
  "customerId": "customer-123",
  "customerEmail": "john@example.com",
  "productName": "Spring Boot Masterclass Book",
  "quantity": 2,
  "unitPrice": 49.99
}
```

### Create Order Response

```json
{
  "orderReference": "550e8400-e29b-41d4-a716-446655440000",
  "customerId": "customer-123",
  "productName": "Spring Boot Masterclass Book",
  "quantity": 2,
  "totalAmount": 99.98,
  "status": "PENDING",
  "invoiceS3Key": null,
  "createdAt": "2024-01-15T10:30:00Z"
}
```

---

## Running the Application

### Prerequisites

- Docker + Docker Compose
- Java 21 (for local run without Docker)
- Maven 3.9+

### Option 1 — Full Docker Compose Stack (Recommended)

```bash
cd 11-spring-cloud-masterclass

# Start everything: app + PostgreSQL + Redis + Kafka + LocalStack
docker-compose up

# Start only infrastructure (run app locally via IDE/Maven)
docker-compose up postgres redis kafka localstack

# With monitoring (Prometheus + Grafana)
docker-compose --profile monitoring up
```

The app starts on `http://localhost:8080`.

### Option 2 — Run Locally Against LocalStack

```bash
# Terminal 1: Start infrastructure only
cd 11-spring-cloud-masterclass
docker-compose up postgres redis kafka localstack

# Terminal 2: Run Spring Boot app
./mvnw spring-boot:run

# Verify LocalStack is running
curl http://localhost:4566/_localstack/health
```

### Verify Services Are Running

```bash
# App health
curl http://localhost:8080/actuator/health | jq .

# AWS service info
curl http://localhost:8080/api/v1/aws/info | jq .

# Create a test order
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-001",
    "customerEmail": "test@example.com",
    "productName": "Test Product",
    "quantity": 1,
    "unitPrice": 29.99
  }'

# List S3 buckets via LocalStack
aws --endpoint-url=http://localhost:4566 s3 ls

# List SQS queues
aws --endpoint-url=http://localhost:4566 sqs list-queues

# List SNS topics
aws --endpoint-url=http://localhost:4566 sns list-topics
```

### Environment Profiles

| Profile | AWS | Database | Description |
|---|---|---|---|
| `default` | LocalStack (localhost:4566) | H2 or PostgreSQL | Local IDE run |
| `docker` | LocalStack (localstack:4566) | PostgreSQL container | Docker Compose |
| `aws` | Real AWS (DefaultCredentials) | RDS PostgreSQL | EKS production |

Activate with: `SPRING_PROFILES_ACTIVE=docker` env var or `-Dspring.profiles.active=docker`.

---

## Running the Tests

```bash
# Unit tests only (no infrastructure required)
./mvnw test -Dtest="OrderServiceTest,OrderControllerTest"

# All tests including integration tests (requires Docker for Testcontainers)
./mvnw verify

# Run with verbose output
./mvnw test -Dsurefire.failIfNoSpecifiedTests=false
```

**Test containers used in `OrderIntegrationTest.java`:**
- `localstack/localstack` — S3, SQS, SNS
- `postgres:15` — database
- `confluentinc/cp-kafka` — Kafka

`TestAwsConfig.java` overrides `AwsConfig` beans to point to the Testcontainers-started
LocalStack instance (dynamic port assigned by Docker).

---

## Configuration Reference

### `application.yml` (default — LocalStack)

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/cloudmasterclass
    username: clouduser
    password: cloudpassword
  data:
    redis:
      host: localhost
      port: 6379
  kafka:
    bootstrap-servers: localhost:9092

aws:
  region: us-east-1
  s3:
    bucket-name: cloud-masterclass-orders
    presigned-url-expiry-minutes: 15
  sqs:
    order-queue-url: http://localhost:4566/000000000000/order-processing-queue
    notification-queue-url: http://localhost:4566/000000000000/notification-queue
    poll-interval-ms: 5000
    polling-enabled: true
  sns:
    order-events-topic-arn: arn:aws:sns:us-east-1:000000000000:order-events
    alerts-topic-arn: arn:aws:sns:us-east-1:000000000000:operational-alerts

localstack:
  endpoint: http://localhost:4566
  access-key: test
  secret-key: test

app:
  outbox:
    relay:
      enabled: true
```

### Key Configuration Properties

| Property | Default | Description |
|---|---|---|
| `aws.region` | `us-east-1` | AWS region for all clients |
| `aws.s3.bucket-name` | `cloud-masterclass-orders` | S3 bucket for invoices |
| `aws.s3.presigned-url-expiry-minutes` | `15` | Presigned URL validity |
| `aws.sqs.poll-interval-ms` | `5000` | SQS polling interval |
| `aws.sqs.polling-enabled` | `true` | Set to `false` to disable consumer in tests |
| `localstack.endpoint` | `http://localhost:4566` | LocalStack base URL |
| `app.outbox.relay.enabled` | `true` | Enable/disable outbox relay |

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `@Profile("!aws")` vs `@Profile("aws")` | `AwsConfig.java` | Same bean interface, different endpoint — seamless local↔production switch |
| `forcePathStyle(true)` | `AwsConfig.java` | Required for LocalStack S3; virtual-hosted-style (`bucket.localhost`) doesn't work locally |
| DefaultCredentialsProvider | `AwsConfig.java` | Checks 6 credential sources in order; IRSA is #5 — zero static secrets in production |
| S3 presigned URLs | `S3StorageService.java` | Redirect clients to S3 directly — avoids proxying large files through your app |
| `ServerSideEncryption.AES256` | `S3StorageService.java` | SSE-S3 set in code; use SSE-KMS in Terraform bucket policy for regulated data |
| SQS visibility timeout | `SqsMessageConsumer.java` | Message is "locked" while processing; explicit delete-after-success prevents data loss |
| Long polling `waitTimeSeconds=20` | `SqsMessageConsumer.java` | Reduces empty SQS responses and per-request costs vs short polling |
| SQS at-least-once delivery | `SqsMessageConsumer.java` | Never assume exactly-once; design consumers to be idempotent using event IDs |
| SNS message attributes | `SnsNotificationService.java` | Subscription filter policies let each subscriber select relevant events — no consumer code coupling |
| SNS fan-out | `SnsNotificationService.java` | One publish reaches multiple independent SQS queues; decouples services |
| `CreateTopic` idempotency | `SnsNotificationService.java` | Safe to call at every startup — returns existing ARN if topic already exists |
| Transactional Outbox | `OutboxService.java` + `OrderService.java` | Atomically save entity + outbox row; eliminates dual-write inconsistency with Kafka |
| `SELECT FOR UPDATE SKIP LOCKED` | `OutboxRelay.java` (comment) | Required for multi-replica outbox relay to avoid duplicate Kafka publishes |
| IRSA | `k8s/base/serviceaccount.yaml` | Pod assumes IAM role via OIDC; `DefaultCredentialsProvider` auto-discovers token — no static AWS keys |
| Kustomize overlays | `k8s/overlays/` | Same base manifests, environment-specific patches — no Helm templating complexity |
| ArgoCD GitOps | `argocd/application-prod.yaml` | `selfHeal: true` reverts manual `kubectl` changes; `prune: true` deletes removed resources |
| `@PostConstruct` initializer | `LocalStackInitializer.java` | Create LocalStack resources at app startup; Terraform creates them in real AWS before deployment |
| Custom `HealthIndicator` | `S3HealthIndicator.java` | Adds AWS connectivity to `/actuator/health`; Kubernetes readiness probe fails if S3 is down |
| Micrometer `Gauge` | `OutboxRelay.java` | Live metric from a repo count — alert if `outbox.events.pending` grows unexpectedly |
