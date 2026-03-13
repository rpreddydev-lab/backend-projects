# 52 - Spring WebFlux Masterclass

A comprehensive guide to building **reactive, non-blocking REST APIs** using Spring WebFlux and Project Reactor.

## Overview

This project demonstrates reactive programming principles with Spring WebFlux — handling high-concurrency workloads with a small number of threads using event-loop based I/O (Netty), `Mono`, and `Flux` reactive types.

## Key Concepts

- **Reactive Programming** with Project Reactor (`Mono`, `Flux`)
- **Spring WebFlux** — non-blocking web framework
- **R2DBC** — reactive, non-blocking database access
- **Netty** as the embedded reactive web server
- **Backpressure** handling and streaming responses
- **WebTestClient** for reactive integration testing

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring WebFlux
- Spring Data R2DBC
- H2 (in-memory reactive database)
- Project Reactor
- JUnit 5 + WebTestClient

## Project Structure

```
src/
├── main/
│   ├── java/com/webflux/
│   │   ├── domain/          # Product entity & reactive repository
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # Reactive ProductService
│   │   └── web/             # Reactive REST controllers & exception handlers
│   └── resources/
│       ├── application.yml
│       ├── schema.sql        # R2DBC schema
│       └── data.sql          # Seed data
└── test/
    └── java/com/webflux/
        ├── WebFluxProductIntegrationTest.java
        └── SpringWebfluxMasterclassApplicationTests.java
```

## Reactive vs Blocking

| Blocking (MVC)         | Reactive (WebFlux)         |
|------------------------|----------------------------|
| Thread-per-request     | Event loop (few threads)   |
| Tomcat                 | Netty                      |
| `List<T>`              | `Flux<T>`                  |
| `Optional<T>`          | `Mono<T>`                  |
| JDBC                   | R2DBC                      |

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
| GET    | `/api/products`     | Get all products    |
| GET    | `/api/products/{id}`| Get product by ID   |
| POST   | `/api/products`     | Create a product    |
| PUT    | `/api/products/{id}`| Update a product    |
| DELETE | `/api/products/{id}`| Delete a product    |
