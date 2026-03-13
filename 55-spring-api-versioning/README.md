# 55 - Spring API Versioning

A comprehensive guide to **API versioning strategies** in Spring Boot — managing multiple API versions to ensure backward compatibility as your API evolves.

## Overview

This project demonstrates four common API versioning approaches in Spring Boot, allowing clients to continue using older API versions while newer versions are rolled out incrementally.

## Versioning Strategies Covered

| Strategy              | Example                                         |
|-----------------------|-------------------------------------------------|
| **URL Path**          | `/api/v1/products`, `/api/v2/products`         |
| **Request Header**    | `X-API-Version: 2`                             |
| **Query Parameter**   | `/api/products?version=2`                      |
| **Content Negotiation**| `Accept: application/vnd.app.v2+json`         |

## Key Concepts

- **URL Versioning** — version embedded in the URI path (most visible, easy to test)
- **Header Versioning** — version specified via custom HTTP header (clean URLs)
- **Content Negotiation** — version via `Accept` media type (RESTful purist approach)
- **Multiple DTOs** — `ProductResponseV1`, `ProductResponseV2`, `ProductResponseV3`
- **Backward Compatibility** — older versions remain functional alongside newer ones

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Data JPA
- H2 (in-memory database)
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/versioning/
│   │   ├── domain/          # Product entity & repository
│   │   ├── dto/             # ProductResponseV1, V2, V3
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # ProductService
│   │   └── web/
│   │       ├── UrlVersioningController.java
│   │       ├── HeaderVersioningController.java
│   │       └── ContentNegotiationVersioningController.java
│   └── resources/
│       └── application.yml
└── test/
    └── java/com/versioning/
        ├── ApiVersioningIntegrationTest.java
        └── SpringApiVersioningApplicationTests.java
```

## Running the Application

```bash
./mvnw spring-boot:run
```

## Running Tests

```bash
./mvnw test
```

## Example Requests

```bash
# URL Versioning
curl http://localhost:8080/api/v1/products
curl http://localhost:8080/api/v2/products

# Header Versioning
curl -H "X-API-Version: 1" http://localhost:8080/api/products
curl -H "X-API-Version: 2" http://localhost:8080/api/products

# Content Negotiation
curl -H "Accept: application/vnd.app.v1+json" http://localhost:8080/api/products
curl -H "Accept: application/vnd.app.v2+json" http://localhost:8080/api/products
```
