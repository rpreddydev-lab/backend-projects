# 50 - Spring Outbox Pattern

A production-ready implementation of the **Transactional Outbox Pattern** using Spring Boot to guarantee reliable event publishing.

## Overview

The Outbox Pattern solves the dual-write problem — ensuring that a database update and a message/event publish either both succeed or both fail. Instead of publishing events directly, events are stored in an `outbox` table within the same transaction and polled/published asynchronously.

## Key Concepts

- **Transactional Outbox** — write events to DB in the same transaction as business data
- **Outbox Poller** — scheduled job that reads unpublished events and dispatches them
- **At-least-once delivery** — guarantees no events are lost even if the app crashes
- **Idempotent consumers** — downstream services handle duplicate events gracefully
- **Spring Scheduling** for the polling mechanism

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Data JPA
- Spring Scheduling
- PostgreSQL (via Testcontainers for tests)
- Flyway
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/outbox/
│   │   ├── domain/          # Order, OutboxEvent entities & repositories
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # OrderService & OutboxEventPoller
│   │   └── web/             # REST controllers & exception handlers
│   └── resources/
│       ├── application.yml
│       └── db/migration/    # Flyway SQL scripts
└── test/
    ├── java/com/outbox/
    │   ├── OutboxPatternIntegrationTest.java
    │   └── SpringOutboxPatternApplicationTests.java
    └── resources/
        └── application-test.yml
```

## How It Works

1. Client places an order via REST API
2. `OrderService` saves the `Order` **and** an `OutboxEvent` in a **single transaction**
3. `OutboxEventPoller` (scheduled every few seconds) reads pending outbox events
4. Events are published (e.g., to Kafka/HTTP) and marked as processed

## Running the Application

```bash
./mvnw spring-boot:run
```

## Running Tests

```bash
./mvnw test
```

## API Endpoints

| Method | Endpoint          | Description      |
|--------|-------------------|------------------|
| POST   | `/api/orders`     | Place an order   |
| GET    | `/api/orders/{id}`| Get order by ID  |
