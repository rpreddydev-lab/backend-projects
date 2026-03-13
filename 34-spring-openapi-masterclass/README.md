# 34 — Spring OpenAPI Masterclass

> **OpenAPI 3.1 documentation** with `springdoc-openapi` — `@Operation`, `@ApiResponse`, `@Parameter`, `@Schema`, security schemes, `GroupedOpenApi` for versioned docs, `OperationCustomizer`, and live Swagger UI.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 |
| **Server port** | 8106 |
| **Database** | H2 in-memory (`openapidb`) |
| **Key dependency** | `springdoc-openapi-starter-webmvc-ui` (OpenAPI 3.1 + Swagger UI) |
| **Swagger UI** | `http://localhost:8106/swagger-ui.html` |
| **API Docs JSON** | `http://localhost:8106/api-docs` |
| **Why it matters** | Self-documenting APIs — type-safe, always-up-to-date documentation that developers can test directly in the browser |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [springdoc-openapi Setup](#springdoc-openapi-setup)
4. [OpenApiConfig — Info, Servers, Security Schemes, Groups](#openapiconfig--info-servers-security-schemes-groups)
5. [Controller Annotations](#controller-annotations)
6. [Schema Documentation — DTOs](#schema-documentation--dtos)
7. [OpenApiCustomizerConfig — Cross-Cutting Enrichment](#openapiCustomizerconfig--cross-cutting-enrichment)
8. [Security Scheme Documentation](#security-scheme-documentation)
9. [GroupedOpenApi — Versioned and Role-Based Groups](#groupedopenapi--versioned-and-role-based-groups)
10. [API Reference](#api-reference)
11. [Running the Application](#running-the-application)
12. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌──────────────────────────────────────────────────────────────────────────┐
│                    springdoc-openapi Processing                            │
│                                                                            │
│  @SpringBootApplication starts → springdoc scans ApplicationContext       │
│                                                                            │
│  ┌──────────────────┐    ┌─────────────────────┐    ┌──────────────────┐ │
│  │  @RestController  │    │   OpenApiConfig      │    │ OpenApiCustomizer│ │
│  │  @Tag             │    │   .masterOpenApi()   │    │ Config           │ │
│  │  @Operation       │───▶│   - Info (title,     │    │ - Per-operation: │ │
│  │  @ApiResponses    │    │     version, license)│    │   X-Correlation- │ │
│  │  @Parameter       │    │   - Servers          │    │   ID header      │ │
│  │  @SecurityReq     │    │   - SecuritySchemes  │    │   429/500 resp   │ │
│  └──────────────────┘    │   - ExternalDocs      │    └──────────────────┘ │
│                            │   GroupedOpenApi:    │                         │
│                            │   - v1-public        │                         │
│                            │   - admin            │                         │
│                            │   - all              │                         │
│                            └─────────────────────┘                         │
│                                     │                                       │
│                                     ▼                                       │
│                     ┌─────────────────────────────┐                        │
│                     │   /api-docs  (JSON spec)      │                       │
│                     │   /swagger-ui.html (UI)       │                       │
│                     └─────────────────────────────┘                        │
└──────────────────────────────────────────────────────────────────────────┘

Route Layout:
  /api/v1/products/**  → ProductController  (group: v1-public, all)
  /api/v1/orders/**    → OrderController    (group: v1-public, all)
  /api/admin/**        → AdminController    (group: admin, all)
  /actuator/**         → actuator           (exposed in Swagger if show-actuator: true)
```

---

## Project Structure

```
34-spring-openapi-masterclass/
├── pom.xml
└── src/main/java/com/openapi/
    ├── SpringOpenApiApplication.java
    ├── config/
    │   ├── OpenApiConfig.java           # @Bean OpenAPI, GroupedOpenApi beans, security schemes
    │   └── OpenApiCustomizerConfig.java # OperationCustomizer — per-operation enrichment
    ├── api/
    │   ├── ProductController.java       # @Tag, @Operation, @ApiResponses, @SecurityRequirement
    │   ├── OrderController.java         # Same annotations, /api/v1/orders
    │   ├── AdminController.java         # @Tag("Admin"), /api/admin, apiKeyAuth security
    │   └── GlobalExceptionHandler.java  # RFC-7807 ProblemDetail
    ├── domain/
    │   ├── Product.java                 # @Entity (SKU, price, category, active flag)
    │   ├── Order.java                   # @Entity with @OneToMany items
    │   ├── OrderItem.java               # @Entity @ManyToOne Product
    │   └── OrderStatus.java             # enum
    ├── dto/
    │   ├── ProductRequest.java          # @Schema on each field (description, example, minimum)
    │   ├── ProductResponse.java         # @Schema on each field
    │   ├── OrderRequest.java
    │   ├── OrderResponse.java
    │   ├── OrderItemRequest.java
    │   ├── OrderItemResponse.java
    │   └── ApiError.java                # Error response DTO used in @Content(@Schema)
    ├── service/
    │   ├── ProductService.java
    │   └── OrderService.java
    └── repository/
        ├── ProductRepository.java
        └── OrderRepository.java
```

---

## springdoc-openapi Setup

### Dependency

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <!-- version managed by spring-boot-starter-parent -->
</dependency>
```

This single dependency includes:
- OpenAPI 3.1 spec generation (`springdoc-openapi-starter-webmvc-api`)
- Swagger UI (`webjars/swagger-ui`)
- Spring MVC integration

### `application.yml` Configuration

```yaml
springdoc:
  api-docs:
    path: /api-docs               # JSON spec URL (default: /v3/api-docs)
  swagger-ui:
    path: /swagger-ui.html        # UI entry point (default: /swagger-ui.html)
    operationsSorter: method      # Sort operations by HTTP method
    tagsSorter: alpha             # Sort tags alphabetically
  show-actuator: true             # Include /actuator endpoints in docs
```

### Auto-Generated vs Customized Docs

| Feature | Auto-generated | Manually added |
|---------|---------------|----------------|
| Endpoint discovery | ✅ From `@RequestMapping` | — |
| HTTP status codes | 200 only | `@ApiResponses` |
| Request body schema | ✅ From Java type | `@Schema` annotations |
| Parameter descriptions | ✅ Name from code | `@Parameter` |
| Tags / groups | ✅ Controller name | `@Tag` |
| Security requirements | ❌ | `@SecurityRequirement` |
| Examples | ❌ | `@Schema(example=...)` |
| Error response schemas | ❌ | `@Content(@Schema)` |

---

## OpenApiConfig — Info, Servers, Security Schemes, Groups

```java
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI masterOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Spring OpenAPI Masterclass")
                .version("1.0.0")
                .description("Comprehensive demonstration of OpenAPI 3.1...")
                .contact(new Contact()
                    .name("API Team")
                    .email("api@example.com")
                    .url("https://example.com"))
                .license(new License()
                    .name("Apache 2.0")
                    .url("https://www.apache.org/licenses/LICENSE-2.0")))
            .servers(List.of(
                new Server().url("http://localhost:8106").description("Local development"),
                new Server().url("https://staging.example.com").description("Staging")
            ))
            .components(new Components()
                .addSecuritySchemes("bearerAuth", bearerJwtScheme())
                .addSecuritySchemes("apiKeyAuth", apiKeyScheme()))
            .externalDocs(new ExternalDocumentation()
                .description("Masterclass Wiki")
                .url("https://github.com/example/spring-openapi-masterclass/wiki"));
    }

    // ── Security Schemes ─────────────────────────────────────────────────────

    private SecurityScheme bearerJwtScheme() {
        return new SecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description("Provide a valid JWT token. Example: `Bearer eyJhbGci...`");
    }

    private SecurityScheme apiKeyScheme() {
        return new SecurityScheme()
            .type(SecurityScheme.Type.APIKEY)
            .in(SecurityScheme.In.HEADER)
            .name("X-API-Key")
            .description("Provide a valid API key in the X-API-Key header.");
    }

    // ── Grouped API Docs ─────────────────────────────────────────────────────

    @Bean
    public GroupedOpenApi publicV1Api() {
        return GroupedOpenApi.builder()
            .group("v1-public")
            .displayName("Public API v1")
            .pathsToMatch("/api/v1/**")
            .build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
            .group("admin")
            .displayName("Admin API")
            .pathsToMatch("/api/admin/**")
            .build();
    }

    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
            .group("all")
            .displayName("All Endpoints")
            .pathsToMatch("/api/**")
            .build();
    }
}
```

### GroupedOpenApi URL Pattern

When groups are defined, separate spec URLs are generated:

| Group | JSON Spec URL | Swagger UI |
|-------|--------------|------------|
| v1-public | `/api-docs/v1-public` | UI → dropdown "v1-public" |
| admin | `/api-docs/admin` | UI → dropdown "admin" |
| all | `/api-docs/all` | UI → dropdown "all" |

---

## Controller Annotations

### `@Tag` — Logical Grouping

```java
@Tag(name = "Products", description = "Catalogue product management — CRUD operations")
@RestController
@RequestMapping("/api/v1/products")
public class ProductController { ... }
```

All endpoints in this controller appear under the **Products** tag in Swagger UI.

### `@Operation` — Endpoint Documentation

```java
@Operation(
    summary = "Create a new product",          // short label in collapsed view
    description = "Creates a product entry. SKU must be unique.",   // expanded detail
    security = @SecurityRequirement(name = "bearerAuth")  // padlock icon in UI
)
@PostMapping
public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest req) { ... }
```

### `@ApiResponses` — All Possible HTTP Status Codes

```java
@ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Product created",
        content = @Content(schema = @Schema(implementation = ProductResponse.class))
    ),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error or duplicate SKU",
        content = @Content(schema = @Schema(implementation = ApiError.class))
    ),
    @ApiResponse(
        responseCode = "404",
        description = "Product not found",
        content = @Content(schema = @Schema(implementation = ApiError.class))
    )
})
```

### `@Parameter` — Path / Query Parameter Documentation

```java
@GetMapping("/{id}")
public ProductResponse findById(
    @Parameter(
        description = "Product ID",
        example = "1",
        required = true
    )
    @PathVariable Long id) { ... }
```

For query parameters with enum types:

```java
@GetMapping("/status/{status}")
public List<OrderResponse> findByStatus(
    @Parameter(
        description = "Order status filter",
        schema = @Schema(implementation = OrderStatus.class),  // enum values shown as dropdown
        required = true
    )
    @PathVariable OrderStatus status) { ... }
```

### `@ArraySchema` — List Response Documentation

```java
@ApiResponse(
    responseCode = "200",
    description = "Product list retrieved successfully",
    content = @Content(
        array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))
    )
)
@GetMapping
public List<ProductResponse> findAll() { ... }
```

---

## Schema Documentation — DTOs

### `@Schema` on DTO Class and Fields

```java
@Schema(description = "Payload for creating or updating a product")
public class ProductRequest {

    @Schema(
        description = "Product name",
        example = "Wireless Keyboard",
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    @NotBlank(message = "Name is required")
    private String name;

    @Schema(
        description = "Unique SKU code",
        example = "KB-WL-001",
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    @NotBlank(message = "SKU is required")
    private String sku;

    @Schema(
        description = "Unit price in USD",
        example = "49.99",
        minimum = "0.01",             // shown as constraint in schema
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    @Positive(message = "Price must be positive")
    private BigDecimal price;

    @Schema(
        description = "Whether product is visible in catalogue",
        example = "true",
        defaultValue = "true"
    )
    private boolean active = true;
}
```

### `@Schema` Attributes Reference

| Attribute | Purpose | Example |
|-----------|---------|---------|
| `description` | Field description in Swagger UI | `"Unit price in USD"` |
| `example` | Sample value rendered in "Try it out" | `"49.99"` |
| `requiredMode` | Marks field as required in spec | `Schema.RequiredMode.REQUIRED` |
| `minimum` / `maximum` | Numeric constraints | `minimum = "0.01"` |
| `minLength` / `maxLength` | String length constraints | `minLength = "3"` |
| `pattern` | Regex constraint | `pattern = "^[A-Z]{2}-\\d{4}$"` |
| `defaultValue` | Default shown in UI | `"true"` |
| `implementation` | Reference to another schema class | `@Schema(implementation = OrderStatus.class)` |
| `hidden` | Exclude field from docs | `hidden = true` |
| `accessMode` | READ_ONLY / WRITE_ONLY / READ_WRITE | `accessMode = Schema.AccessMode.READ_ONLY` |

---

## OpenApiCustomizerConfig — Cross-Cutting Enrichment

`OperationCustomizer` runs for **every operation** and can add cross-cutting metadata:

```java
@Configuration
public class OpenApiCustomizerConfig {

    @Bean
    public OperationCustomizer globalOperationCustomizer() {
        return (Operation operation, HandlerMethod handlerMethod) -> {

            // 1 — Add X-Correlation-ID header parameter to every endpoint
            operation.addParametersItem(
                new HeaderParameter()
                    .name("X-Correlation-ID")
                    .description("Optional correlation ID for distributed tracing")
                    .required(false)
                    .schema(new StringSchema())
            );

            // 2 — Add 429 Too Many Requests response if not already declared
            if (!operation.getResponses().containsKey("429")) {
                operation.getResponses().addApiResponse("429",
                    new ApiResponse().description("Too many requests — rate limit exceeded"));
            }

            // 3 — Add 500 Internal Server Error if not already declared
            if (!operation.getResponses().containsKey("500")) {
                operation.getResponses().addApiResponse("500",
                    new ApiResponse().description("Internal server error"));
            }

            return operation;
        };
    }
}
```

### Customizer Types Comparison

| Interface | Scope | Use Case |
|-----------|-------|----------|
| `OperationCustomizer` | Per-operation | Add common headers, error responses |
| `GlobalOpenApiCustomizer` | Whole spec | Add global extensions, servers |
| `OpenApiCustomizer` | Per-GroupedOpenApi | Customize one API group only |
| `RouterOperationCustomizer` | Functional routing | WebFlux functional routes |

---

## Security Scheme Documentation

### Declaring Schemes in `OpenApiConfig`

```java
// bearerAuth: standard JWT Bearer token
new SecurityScheme()
    .type(SecurityScheme.Type.HTTP)
    .scheme("bearer")
    .bearerFormat("JWT");

// apiKeyAuth: custom header API key
new SecurityScheme()
    .type(SecurityScheme.Type.APIKEY)
    .in(SecurityScheme.In.HEADER)
    .name("X-API-Key");
```

### Applying Schemes on Endpoints

```java
// Endpoint-level — only this operation requires auth
@Operation(summary = "Create product",
           security = @SecurityRequirement(name = "bearerAuth"))
@PostMapping
public ResponseEntity<ProductResponse> create(...) { ... }

// Admin endpoints use API key
@Operation(summary = "List all products (admin view)",
           security = @SecurityRequirement(name = "apiKeyAuth"))
@GetMapping("/products")
public List<ProductResponse> allProducts() { ... }
```

### Security Scheme Types

| `SecurityScheme.Type` | Description |
|----------------------|-------------|
| `HTTP` | HTTP authentication (`basic`, `bearer`) |
| `APIKEY` | API key in header, query, or cookie |
| `OAUTH2` | OAuth 2.0 flows |
| `OPENIDCONNECT` | OpenID Connect |

---

## API Reference

### Products (`/api/v1/products`)

| Method | URL | Auth | Description |
|--------|-----|------|-------------|
| `GET` | `/api/v1/products` | None | List all products |
| `GET` | `/api/v1/products/{id}` | None | Get by ID |
| `GET` | `/api/v1/products/sku/{sku}` | None | Get by SKU |
| `GET` | `/api/v1/products/active` | None | Active products only |
| `GET` | `/api/v1/products/category/{cat}` | None | Filter by category |
| `POST` | `/api/v1/products` | bearerAuth | Create product |
| `PUT` | `/api/v1/products/{id}` | bearerAuth | Update product |
| `DELETE` | `/api/v1/products/{id}` | bearerAuth | Delete product |

### Orders (`/api/v1/orders`)

| Method | URL | Auth | Description |
|--------|-----|------|-------------|
| `GET` | `/api/v1/orders` | bearerAuth | List all orders |
| `GET` | `/api/v1/orders/{id}` | None | Get by ID |
| `GET` | `/api/v1/orders/number/{num}` | None | Get by order number |
| `GET` | `/api/v1/orders/customer/{email}` | None | Orders by customer |
| `GET` | `/api/v1/orders/status/{status}` | None | Orders by status |
| `POST` | `/api/v1/orders` | None | Place new order |
| `PATCH` | `/api/v1/orders/{id}/status` | bearerAuth | Update order status |
| `DELETE` | `/api/v1/orders/{id}` | bearerAuth | Cancel order |

### Admin (`/api/admin`)

| Method | URL | Auth | Description |
|--------|-----|------|-------------|
| `GET` | `/api/admin/products` | apiKeyAuth | Full catalogue (incl. inactive) |
| `GET` | `/api/admin/health` | apiKeyAuth | Service health summary |
| `PATCH` | `/api/admin/products/{id}/toggle-active` | apiKeyAuth | Toggle active flag |

### Documentation Endpoints

| URL | Description |
|-----|-------------|
| `http://localhost:8106/swagger-ui.html` | Swagger UI (interactive) |
| `http://localhost:8106/api-docs` | Full OpenAPI 3.1 JSON spec |
| `http://localhost:8106/api-docs/v1-public` | Public API group spec |
| `http://localhost:8106/api-docs/admin` | Admin group spec |
| `http://localhost:8106/api-docs/all` | All endpoints spec |

### cURL Examples

```bash
# Create a product
curl -s -X POST http://localhost:8106/api/v1/products \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.example" \
  -d '{
    "name": "Wireless Keyboard",
    "sku": "KB-WL-001",
    "price": 49.99,
    "stockQuantity": 250,
    "category": "Electronics"
  }' | jq .

# Get product by SKU
curl -s http://localhost:8106/api/v1/products/sku/KB-WL-001 | jq .

# Get active products
curl -s http://localhost:8106/api/v1/products/active | jq .

# Place an order
curl -s -X POST http://localhost:8106/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerName": "Alice",
    "customerEmail": "alice@example.com",
    "items": [{ "productId": 1, "quantity": 2 }]
  }' | jq .

# Admin health summary
curl -s http://localhost:8106/api/admin/health \
  -H "X-API-Key: secret-admin-key" | jq .

# Download OpenAPI spec
curl -s http://localhost:8106/api-docs | jq . > openapi-spec.json
```

---

## Running the Application

```bash
cd 34-spring-openapi-masterclass
mvn spring-boot:run
```

Then open **http://localhost:8106/swagger-ui.html** in a browser.

- Use the **group dropdown** (top-right) to switch between `v1-public`, `admin`, `all`
- Click **Authorize** to input a Bearer token or API key
- Click any endpoint → **Try it out** → **Execute** to make live calls

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **springdoc-openapi** | Single dependency generates OpenAPI 3.1 JSON + Swagger UI from Spring MVC annotations |
| 2 | **`@Tag`** | Groups related endpoints; placed at class level on `@RestController`; maps to collapsible section in Swagger UI |
| 3 | **`@Operation`** | Documents a single endpoint with `summary` (one-liner) and `description` (markdown-compatible detail) |
| 4 | **`@ApiResponse` + `@Content`** | Documents all possible HTTP responses with status code, description, and schema reference |
| 5 | **`@ArraySchema`** | Required when the response body is a `List<T>` — use instead of `@Schema` to correctly generate an array type |
| 6 | **`@Parameter`** | Documents path variables and query params with description, example, and `required` flag |
| 7 | **`@Schema` on DTOs** | Field-level documentation with `description`, `example`, `minimum/maximum`, `requiredMode`, `defaultValue` |
| 8 | **`@SecurityRequirement`** | Links an endpoint to a named security scheme declared in `Components`; adds padlock icon in UI |
| 9 | **`SecurityScheme`** types | HTTP Bearer JWT vs API key in header — declared once in `Components`, referenced many times |
| 10 | **`GroupedOpenApi`** | Creates separate API groups (e.g., by version or role) each with its own JSON spec URL and Swagger UI tab |
| 11 | **`OperationCustomizer`** | Adds cross-cutting concerns (common headers, universal error responses) to every operation programmatically |
| 12 | **`GlobalOpenApiCustomizer`** | Modifies the entire spec once — useful for adding global extensions or overriding default info |
| 13 | **`application.yml` config** | `springdoc.api-docs.path` and `springdoc.swagger-ui.path` control URL locations; `operationsSorter: method` sorts by HTTP verb |
| 14 | **`ApiError` DTO** | Always document error response schemas — using a dedicated `ApiError` class makes error contracts explicit and testable |
