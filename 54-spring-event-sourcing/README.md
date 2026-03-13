# 54 - Spring Event Sourcing

A full implementation of the **Event Sourcing** pattern in Spring Boot — storing state as an immutable sequence of events rather than current snapshots.

## Overview

Instead of storing just the current state of an entity, Event Sourcing captures every change as a domain event. The current state is derived by replaying all past events. This provides a complete audit trail, temporal queries, and enables event-driven architectures.

## Key Concepts

- **Event Store** — append-only table storing all domain events as JSON
- **Event Replay** — reconstructing current state by replaying stored events
- **Domain Events** — `AccountOpened`, `MoneyDeposited`, `MoneyWithdrawn`, `AccountClosed`
- **Projections** — read-optimized views built from events
- **CQRS alignment** — separating write (event store) from read (projections)
- **Optimistic Locking** — using event version to prevent concurrent conflicts

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Data JPA
- PostgreSQL (via Testcontainers for tests)
- Flyway
- Jackson (event payload serialization)
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/eventsourcing/
│   │   ├── domain/          # Account aggregate, AccountEvent, event payloads, repositories
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # AccountService (event sourcing logic)
│   │   └── web/             # REST controllers & exception handlers
│   └── resources/
│       ├── application.yml
│       └── db/migration/    # Flyway SQL scripts
└── test/
    ├── java/com/eventsourcing/
    │   ├── EventSourcingIntegrationTest.java
    │   └── SpringEventSourcingApplicationTests.java
    └── resources/
        └── application-test.yml
```

## Event Flow

```
Command → Service → Append Event to Store → Update Projection
Query   → Read Projection (or Replay Events)
```

## Running the Application

```bash
./mvnw spring-boot:run
```

## Running Tests

```bash
./mvnw test
```

## API Endpoints

| Method | Endpoint                         | Description              |
|--------|----------------------------------|--------------------------|
| POST   | `/api/accounts`                  | Open a new account       |
| POST   | `/api/accounts/{id}/deposit`     | Deposit money            |
| POST   | `/api/accounts/{id}/withdraw`    | Withdraw money           |
| POST   | `/api/accounts/{id}/close`       | Close account            |
| GET    | `/api/accounts/{id}`             | Get account state        |
| GET    | `/api/accounts/{id}/events`      | Get full event history   |
