# 53 - Spring OAuth2 Resource Server

A secure **OAuth2 Resource Server** implementation using Spring Security — protecting REST APIs with JWT-based authentication and role-based authorization.

## Overview

This project demonstrates how to configure a Spring Boot application as an **OAuth2 Resource Server** that validates JWT access tokens issued by an Authorization Server (e.g., Keycloak, Auth0, Okta). It covers scopes, roles, and method-level security.

## Key Concepts

- **OAuth2 Resource Server** — validates incoming JWT Bearer tokens
- **JWT Validation** — signature verification, expiry, issuer, and audience checks
- **Role-Based Access Control (RBAC)** — `ROLE_USER`, `ROLE_ADMIN`
- **Method-Level Security** — `@PreAuthorize` annotations
- **Custom JWT Claim Extraction** — mapping custom claims to Spring authorities
- **Test Security Config** — mock JWTs for integration testing without a real auth server

## Tech Stack

- Java 21
- Spring Boot 3.x
- Spring Security (OAuth2 Resource Server)
- Spring Data JPA
- H2 (in-memory database)
- JUnit 5

## Project Structure

```
src/
├── main/
│   ├── java/com/oauth2/
│   │   ├── config/          # SecurityConfig with JWT resource server setup
│   │   ├── domain/          # Article entity & repository
│   │   ├── dto/             # Request/Response DTOs
│   │   ├── exception/       # Custom exceptions
│   │   ├── service/         # ArticleService with authorization checks
│   │   └── web/             # REST controllers & exception handlers
│   └── resources/
│       └── application.yml
└── test/
    ├── java/com/oauth2/
    │   ├── config/TestSecurityConfig.java
    │   ├── OAuth2ArticleIntegrationTest.java
    │   └── SpringOauth2ResourceServerApplicationTests.java
    └── resources/
        └── application-test.yml
```

## Security Flow

```
Client → Bearer JWT → Resource Server → Validate JWT → Extract Roles → Authorize Request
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

| Method | Endpoint              | Required Role | Description           |
|--------|-----------------------|---------------|-----------------------|
| GET    | `/api/articles`       | `ROLE_USER`   | Get all articles      |
| GET    | `/api/articles/{id}`  | `ROLE_USER`   | Get article by ID     |
| POST   | `/api/articles`       | `ROLE_ADMIN`  | Create an article     |
| PUT    | `/api/articles/{id}`  | `ROLE_ADMIN`  | Update an article     |
| DELETE | `/api/articles/{id}`  | `ROLE_ADMIN`  | Delete an article     |

### Example Request

```bash
curl -H "Authorization: Bearer <JWT_TOKEN>" http://localhost:8080/api/articles
```
