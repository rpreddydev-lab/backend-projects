# 45 — Spring REST Best Practices

## What Is This Project?

A definitive reference for **production-grade REST API design** with Spring Boot. Covers the topics interviewers test most: versioning strategies, HATEOAS, MapStruct, RFC 7807 error responses, ETags, idempotency, and OpenAPI documentation.

**Port:** `8117` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. API Versioning Strategies

| Strategy | Example | Pros / Cons |
|----------|---------|-------------|
| **URI path** | `/api/v1/products` | Simple, cacheable; pollutes URI |
| **Request param** | `/api/products?version=2` | Simple; not RESTful |
| **Accept header** | `Accept: application/vnd.app.v2+json` | Clean URI; harder to test in browser |
| **Custom header** | `X-API-Version: 2` | Flexible; non-standard |

Implementation notes:
- Use `@RequestMapping` per version package (`api.v1`, `api.v2`)
- Use `@ConditionalOnProperty` to enable/disable versions
- Keep backward compatibility — never remove a field, use deprecation headers

---

### 2. HATEOAS / HAL

```java
// EntityModel wraps a single resource + links
EntityModel<ProductDto> model = EntityModel.of(dto);
model.add(linkTo(methodOn(ProductController.class).findById(dto.id())).withSelfRel());
model.add(linkTo(methodOn(ProductController.class).findAll()).withRel("products"));

// CollectionModel wraps a list
CollectionModel<EntityModel<ProductDto>> collection = CollectionModel.of(models);
collection.add(linkTo(methodOn(ProductController.class).findAll()).withSelfRel());

// PagedModel for paginated collections
PagedModel<EntityModel<ProductDto>> paged = assembler.toModel(page);
```

Key classes:
- `RepresentationModel` — base class to extend for rich link support
- `EntityModel<T>` — wraps single resource
- `CollectionModel<T>` — wraps collection
- `PagedModel<T>` — wraps paginated result with page metadata
- `WebMvcLinkBuilder.linkTo(methodOn(...))` — type-safe link building

---

### 3. MapStruct

```java
@Mapper(componentModel = "spring")
public interface ProductMapper {
    ProductDto toDto(Product entity);
    Product toEntity(CreateProductRequest request);

    @Mapping(target = "id", ignore = true)  // don't overwrite ID on update
    void updateEntity(UpdateProductRequest request, @MappingTarget Product entity);
}
```

Interview points:
- `componentModel = "spring"` → generates a Spring `@Component`, inject with `@Autowired`
- `@Mapping(target = "x", source = "y")` — rename fields
- `@Mapping(target = "x", ignore = true)` — skip field
- `@MappingTarget` — update existing object in place (no new object allocation)
- `@AfterMapping` / `@BeforeMapping` — add custom logic around generated code
- MapStruct runs at **compile time** — zero reflection, faster than ModelMapper
- Lombok interaction: `lombok-mapstruct-binding` must be declared AFTER MapStruct in `annotationProcessorPaths`

---

### 4. RFC 7807 — ProblemDetail (Spring 6+)

```java
// Spring 6 built-in — no custom exception handler needed for standard cases
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ProductNotFoundException.class)
    ProblemDetail handleNotFound(ProductNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Product Not Found");
        pd.setType(URI.create("https://api.example.com/errors/not-found"));
        pd.setProperty("productId", ex.getProductId());  // custom extension fields
        return pd;
    }
}
```

Response shape:
```json
{
  "type": "https://api.example.com/errors/not-found",
  "title": "Product Not Found",
  "status": 404,
  "detail": "Product with ID 42 not found",
  "instance": "/api/v1/products/42",
  "productId": 42
}
```

---

### 5. ETags — Conditional Requests

```java
// Register once — Spring auto-computes ETag from response body MD5
@Bean
ShallowEtagHeaderFilter etagFilter() {
    return new ShallowEtagHeaderFilter();
}
```

Flow:
1. Client sends `GET /products/1` → server returns `200` + `ETag: "abc123"`
2. Client caches response, stores ETag
3. Next request: `GET /products/1` with `If-None-Match: "abc123"`
4. If unchanged → `304 Not Modified` (empty body, saves bandwidth)
5. If changed → `200` with new body + new ETag

`If-Modified-Since` / `Last-Modified` headers work the same way with dates.

---

### 6. Idempotency Keys

```java
@PostMapping("/orders")
ResponseEntity<OrderDto> createOrder(
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @RequestBody @Valid CreateOrderRequest request) {
    // Check cache/DB for existing result with this key
    // If found → return cached response (same HTTP status)
    // If not → process, store result, return
}
```

Interview points:
- POST and PATCH are NOT idempotent by default — idempotency keys make them safe to retry
- Store key + response in Redis with TTL (e.g., 24 h)
- Return exact same response on duplicate — same status code, same body
- `GET`, `PUT`, `DELETE` are idempotent by definition (RFC 9110)

---

### 7. Pagination & Sorting Best Practices

```
GET /api/v1/products?page=0&size=20&sort=name,asc&sort=price,desc
```

```java
// Controller
Page<ProductDto> findAll(Pageable pageable);  // Spring auto-resolves from query params

// Response: PagedModel with navigation links (prev, next, first, last)
```

Best practices:
- Always paginate list endpoints — never return unbounded collections
- Default page size in `application.yml`: `spring.data.web.pageable.default-page-size=20`
- Cap max page size: `spring.data.web.pageable.max-page-size=100`
- Return `PagedModel` (HATEOAS) for API consumers, plain `Page` for internal use

---

### 8. Request Validation

```java
public record CreateProductRequest(
    @NotBlank(message = "Name is required") String name,
    @DecimalMin(value = "0.01", message = "Price must be positive") BigDecimal price,
    @Size(max = 500) String description,
    @NotNull @Valid CategoryRequest category   // nested validation
) {}
```

Custom validator:
```java
@Constraint(validatedBy = UniqueSkuValidator.class)
@interface UniqueSku { String message() default "SKU already exists"; ... }
```

---

### 9. OpenAPI / SpringDoc

```yaml
# application.yml
springdoc:
  api-docs:
    path: /api-docs
  swagger-ui:
    path: /swagger-ui.html
    operationsSorter: method
```

```java
@Operation(summary = "Create product", description = "Creates a new product in the catalogue")
@ApiResponse(responseCode = "201", description = "Created",
    content = @Content(schema = @Schema(implementation = ProductDto.class)))
@ApiResponse(responseCode = "400", description = "Validation failed",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@PostMapping
ResponseEntity<ProductDto> create(@RequestBody @Valid CreateProductRequest request) { ... }
```

---

### 10. HTTP Caching Headers

| Header | Purpose |
|--------|---------|
| `Cache-Control: max-age=3600` | Cache response for 1 hour |
| `Cache-Control: no-cache` | Must revalidate with server (ETag) |
| `Cache-Control: no-store` | Never cache (sensitive data) |
| `Vary: Accept-Encoding` | Separate caches per encoding |

---

## Running the Project

```bash
cd 45-spring-rest-best-practices
mvn spring-boot:run
# Swagger UI:  http://localhost:8117/swagger-ui.html
# OpenAPI JSON: http://localhost:8117/api-docs
# H2 console:  http://localhost:8117/h2-console
```
