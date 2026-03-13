# 51 - Spring Idempotency Masterclass

A practical implementation of **API Idempotency** in Spring Boot — ensuring that duplicate requests produce the same result without side effects.

## Overview

Idempotency is critical for payment systems, order processing, and any API where clients may retry requests (due to network failures, timeouts, etc.). This project demonstrates how to implement idempotency keys at the API layer using Spring Boot.

## Key Concepts

- **Idempotency Keys** — clients send a unique `Idempotency-Key` header with each request
- **Idempotency Store** — stores the result of the first request keyed by the idempotency key
- **Duplicate Detection** — subsequent requests with the same key return the cached response
- **Payment Processing** — practical use case demonstrating idempotent payment creation
- **TTL / Expiry** — idempotency records expire after a configurable period

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Data JPA
- PostgreSQL (via Testcontainers for tests)
- Flyway
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/idempotency/
│   │   ├── domain/          # Payment, IdempotencyRecord entities & repositories
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # PaymentService with idempotency logic
│   │   └── web/             # REST controllers & exception handlers
│   └── resources/
│       └── application.yml
└── test/
    ├── java/com/idempotency/
    │   ├── IdempotencyIntegrationTest.java
    │   └── SpringIdempotencyMasterclassApplicationTests.java
    └── resources/
        └── application-test.yml
```

## How It Works

1. Client sends `POST /api/payments` with header `Idempotency-Key: <uuid>`
2. Server checks if this key has been seen before
3. If **new** — process payment, store result mapped to the key, return response
4. If **duplicate** — return the previously stored response without reprocessing

## Running the Application

```bash
./mvnw spring-boot:run
```

## Running Tests

```bash
./mvnw test
```

## API Endpoints

| Method | Endpoint             | Description                         |
|--------|----------------------|-------------------------------------|
| POST   | `/api/payments`      | Create a payment (idempotent)       |
| GET    | `/api/payments/{id}` | Get payment by ID                   |

### Request Header

```
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
```
