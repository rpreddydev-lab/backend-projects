# 49 - Spring Testcontainers Masterclass

A comprehensive guide to integration testing with **Testcontainers** in Spring Boot applications.

## Overview

This project demonstrates how to use Testcontainers to run real infrastructure (databases, message brokers, etc.) in Docker containers during integration tests — enabling reliable, reproducible, and environment-independent tests.

## Key Concepts

- **Testcontainers** for spinning up Docker-based dependencies in tests
- **PostgreSQL container** for real database integration tests
- **Spring Boot Test** with `@SpringBootTest` and full application context
- **Flyway** database migrations applied automatically in tests
- **ProductRepository** and **ProductService** tested end-to-end

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Data JPA
- PostgreSQL (via Testcontainers)
- Flyway
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/testcontainers/
│   │   ├── domain/          # Product entity & repository
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # Business logic
│   │   └── web/             # REST controllers & exception handlers
│   └── resources/
│       ├── application.yml
│       └── db/migration/    # Flyway SQL scripts
└── test/
    ├── java/com/testcontainers/
    │   ├── ProductIntegrationTest.java
    │   └── SpringTestcontainersMasterclassApplicationTests.java
    └── resources/
        └── application-test.yml
```

## Running the Tests

> Docker must be running on your machine.

```bash
./mvnw test
```

## API Endpoints

| Method | Endpoint            | Description         |
|--------|---------------------|---------------------|
| GET    | `/api/products`     | Get all products    |
| GET    | `/api/products/{id}`| Get product by ID   |
| POST   | `/api/products`     | Create a product    |
| PUT    | `/api/products/{id}`| Update a product    |
| DELETE | `/api/products/{id}`| Delete a product    |
