# 56 - Spring Clean Architecture

A production-grade implementation of **Clean Architecture** (also known as Ports & Adapters) in Spring Boot — separating business rules from frameworks and infrastructure concerns.

## Overview

Clean Architecture organizes code into concentric layers where dependencies only point inward. The innermost layer (domain) has zero dependencies on frameworks, databases, or the web — making business logic fully testable and portable.

## Architecture Layers

```
┌─────────────────────────────────────┐
│           Web (Controllers)         │  ← Outermost: Frameworks & Drivers
├─────────────────────────────────────┤
│        Infrastructure (JPA)        │  ← Interface Adapters
├─────────────────────────────────────┤
│     Application (Use Cases)        │  ← Application Business Rules
├─────────────────────────────────────┤
│         Domain (Entities)          │  ← Enterprise Business Rules (innermost)
└─────────────────────────────────────┘
```

## Key Concepts

- **Domain Layer** — `Product` entity, `ProductRepository` interface, domain exceptions (no Spring deps)
- **Application Layer** — Use cases: `CreateProductUseCase`, `GetProductUseCase`, `UpdateProductUseCase`, `DeleteProductUseCase`, `ListProductsUseCase`
- **Infrastructure Layer** — `ProductJpaEntity`, `ProductRepositoryAdapter`, `SpringDataProductRepository`
- **Web Layer** — `ProductController`, `ProductRequest`, `ProductResponse`, `GlobalExceptionHandler`
- **Dependency Rule** — outer layers depend on inner layers, never the reverse
- **Use Case Config** — Spring `@Configuration` wires use cases with their dependencies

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
│   ├── java/com/cleanarch/
│   │   ├── domain/            # Product entity, ProductRepository (interface), exceptions
│   │   ├── application/       # Use case classes (pure Java, no Spring)
│   │   ├── infrastructure/    # JPA entity, repository adapter, Spring Data repo
│   │   └── web/               # Controllers, DTOs, exception handler
│   └── resources/
│       ├── application.yml
│       └── db/migration/      # Flyway SQL scripts
└── test/
    ├── java/com/cleanarch/
    │   ├── CleanArchitectureIntegrationTest.java
    │   └── SpringCleanArchitectureApplicationTests.java
    └── resources/
        └── application-test.yml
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

| Method | Endpoint            | Description         |
|--------|---------------------|---------------------|
| GET    | `/api/products`     | List all products   |
| GET    | `/api/products/{id}`| Get product by ID   |
| POST   | `/api/products`     | Create a product    |
| PUT    | `/api/products/{id}`| Update a product    |
| DELETE | `/api/products/{id}`| Delete a product    |
