# 16 — Spring Multi-Tenancy Masterclass

## What Is This Project?

A **comprehensive multi-tenancy reference** built on Spring Boot 3.2 that demonstrates how
to serve multiple tenants (customers / organizations) from a single application deployment.

The project uses a **Book/Product/Customer** domain to show row-level tenant isolation:
every request carries a `X-Tenant-ID` header, a `HandlerInterceptor` stores that in a
`ThreadLocal`, and every service method reads from that context to scope all DB queries.

---

## Why Does It Exist?

| Problem | Multi-Tenancy Solution |
|---|---|
| "Each customer needs their own data — data must never bleed between tenants" | `tenant_id` discriminator column on every row; every query explicitly filters by it |
| "I don't want to deploy a separate application per customer" | Single deployment, single schema — row-level isolation handled in code |
| "The tenant identity needs to flow through the whole request without being passed explicitly" | `TenantContext` (InheritableThreadLocal) — set in interceptor, read in service, cleared after completion |
| "A future migration to schema-per-tenant or DB-per-tenant should be transparent" | `multitenancy.strategy` config property — architecture is ready for Flyway per-tenant schemas |
| "Tenant ID must not arrive from a query parameter in production" | Interceptor resolution order: JWT claim → `X-Tenant-ID` header → query param → default |

---

## Multi-Tenancy Strategies Comparison

| Strategy | Isolation | Cost | Complexity | Shown In |
|---|---|---|---|---|
| **Row-level** (discriminator) | Low — shared schema | Cheapest | Low | ✅ This project |
| **Schema-per-tenant** | Medium — same DB, separate schemas | Medium | Medium | Configured, not fully implemented |
| **Database-per-tenant** | Highest — separate DB | Expensive | High | Config property only |

### Row-Level Isolation (implemented)

All tenants share **one table**. Every row has a `tenant_id` column. All queries add
`WHERE tenant_id = ?` automatically.

```
products table:
┌────┬────────────┬──────────────┬───────────┐
│ id │ tenant_id  │ name         │ price     │
├────┼────────────┼──────────────┼───────────┤
│  1 │ acme-corp  │ Widget A     │ 10.00     │
│  2 │ globex     │ Widget B     │ 15.00     │
│  3 │ acme-corp  │ Widget C     │ 20.00     │
└────┴────────────┴──────────────┴───────────┘
Request with X-Tenant-ID: acme-corp → sees rows 1, 3 only
Request with X-Tenant-ID: globex   → sees row 2 only
```

---

## How Is It Implemented?

```
HTTP Request
│  X-Tenant-ID: acme-corp
▼
┌─────────────────────────────┐
│  TenantInterceptor          │
│  preHandle()                │
│  ├─ X-Tenant-ID header      │
│  ├─ ?tenantId= param        │
│  └─ default                 │
│  TenantContext.set("acme")  │
└──────────────┬──────────────┘
               │  InheritableThreadLocal
               ▼
┌──────────────────────────────────────┐
│  ProductController / CustomerController│
│  @GetMapping @PostMapping etc        │
└──────────────┬───────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│  ProductService / CustomerService    │
│  private String currentTenant() {   │
│    return TenantContext.getTenantId()│
│  }                                  │
│  productRepository.findByTenantId(  │
│    currentTenant())                 │
└──────────────┬───────────────────────┘
               │
               ▼
┌──────────────────────────────────────┐
│  ProductRepository                  │
│  findByTenantId(String tenantId)    │
│  findByIdAndTenantId(Long, String)  │
└──────────────┬───────────────────────┘
               │  SQL: WHERE tenant_id = 'acme-corp'
               ▼
┌──────────────────────────────────────┐
│  H2 / PostgreSQL (shared tables)    │
└──────────────────────────────────────┘

After response:
TenantInterceptor.afterCompletion() → TenantContext.clear()
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [TenantContext — ThreadLocal Propagation](#1-tenantcontext--threadlocal-propagation)
   - [TenantInterceptor — Tenant Resolution](#2-tenantinterceptor--tenant-resolution)
   - [TenantAwareEntity — Base Mapped Superclass](#3-tenantawareentity--base-mapped-superclass)
   - [Row-Level Filtering in Repository](#4-row-level-filtering-in-repository)
   - [Service Layer — Enforce Tenant Scope](#5-service-layer--enforce-tenant-scope)
   - [Schema-per-Tenant Strategy (Overview)](#6-schema-per-tenant-strategy-overview)
   - [Database-per-Tenant Strategy (Overview)](#7-database-per-tenant-strategy-overview)
   - [Security — Extract Tenant from JWT](#8-security--extract-tenant-from-jwt)
   - [Testing Multi-Tenant Scenarios](#9-testing-multi-tenant-scenarios)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| spring-boot-starter-web | 3.2.3 | REST controllers, HandlerInterceptor |
| spring-boot-starter-data-jpa | 3.2.3 | JPA entities + Spring Data repositories |
| spring-boot-starter-security | 3.2.3 | JWT extraction for tenant identity in production |
| spring-boot-starter-validation | 3.2.3 | `@NotBlank`, `@Positive` on request payloads |
| flyway-core | 10.x | Per-tenant schema migrations (schema strategy) |
| H2 Database | 2.x | In-memory DB for development |
| Java | 21 | LTS runtime (InheritableThreadLocal, virtual threads) |

---

## Project Structure

```
16-spring-multitenancy-masterclass/
└── src/
    ├── main/
    │   ├── java/com/multitenancy/
    │   │   ├── SpringMultitenancyApplication.java
    │   │   ├── context/
    │   │   │   └── TenantContext.java         # InheritableThreadLocal tenant storage
    │   │   ├── interceptor/
    │   │   │   └── TenantInterceptor.java     # Reads X-Tenant-ID → sets TenantContext
    │   │   ├── config/
    │   │   │   ├── WebConfig.java             # Registers TenantInterceptor for /api/**
    │   │   │   └── SecurityConfig.java        # Permit-all for demo; JWT extraction hook
    │   │   ├── entity/
    │   │   │   ├── TenantAwareEntity.java     # @MappedSuperclass with tenant_id column
    │   │   │   ├── Product.java               # extends TenantAwareEntity
    │   │   │   └── Customer.java              # extends TenantAwareEntity
    │   │   ├── repository/
    │   │   │   ├── ProductRepository.java     # findByTenantId, findByIdAndTenantId etc
    │   │   │   └── CustomerRepository.java
    │   │   ├── service/
    │   │   │   ├── ProductService.java        # scopes all ops to currentTenant()
    │   │   │   └── CustomerService.java
    │   │   └── controller/
    │   │       ├── ProductController.java
    │   │       ├── CustomerController.java
    │   │       └── GlobalExceptionHandler.java
    │   └── resources/
    │       └── application.yml                # port 8094; multitenancy.strategy=schema
    └── test/
        └── java/com/multitenancy/
            ├── ProductServiceTest.java         # unit tests
            └── MultitenancyIntegrationTest.java # tenant isolation integration tests
```

---

## Core Concepts

### 1. TenantContext — ThreadLocal Propagation

`TenantContext` is the central tenant carrier — a static `InheritableThreadLocal` that makes
the current tenant accessible from **anywhere** in the request thread without passing it
explicitly through every method signature.

```java
public final class TenantContext {

    // InheritableThreadLocal allows child threads (async tasks) to inherit the tenant
    private static final ThreadLocal<String> CURRENT_TENANT = new InheritableThreadLocal<>();

    private TenantContext() {}  // static utility — no instances

    public static void setTenantId(String tenantId) { CURRENT_TENANT.set(tenantId); }
    public static String getTenantId() { return CURRENT_TENANT.get(); }
    public static void clear() { CURRENT_TENANT.remove(); }
    public static boolean hasTenant() { return CURRENT_TENANT.get() != null; }
}
```

**`InheritableThreadLocal` vs `ThreadLocal`:**
- `ThreadLocal` — value is isolated per thread; child threads start with `null`
- `InheritableThreadLocal` — child threads **inherit** the parent's value at creation time
- For async tasks spawned within a request (e.g., `@Async` methods), use
  `InheritableThreadLocal` so the tenant propagates to the child thread automatically

**⚠️ Virtual Threads / Thread Pools:** With thread pool reuse, `InheritableThreadLocal`
can leak a stale tenant to a reused thread. Always call `TenantContext.clear()` in
`afterCompletion`. With Java 21 virtual threads, prefer passing tenant as method context.

---

### 2. TenantInterceptor — Tenant Resolution

The interceptor extracts the tenant from every request **before** the controller runs,
and clears the context **after** the response is sent (even on error).

```java
@Component
public class TenantInterceptor implements HandlerInterceptor {

    public static final String TENANT_HEADER = "X-Tenant-ID";
    public static final String DEFAULT_TENANT = "default";

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {
        // Resolution order: header → query param → default
        String tenantId = request.getHeader(TENANT_HEADER);
        if (tenantId == null || tenantId.isBlank()) {
            tenantId = request.getParameter("tenantId");
        }
        if (tenantId == null || tenantId.isBlank()) {
            tenantId = DEFAULT_TENANT;
        }
        TenantContext.setTenantId(tenantId.trim().toLowerCase());
        return true;   // continue to controller
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp,
                                Object handler, Exception ex) {
        TenantContext.clear();   // CRITICAL — prevents tenant leak on thread pool reuse
    }
}
```

**Registered for all `/api/**` endpoints:**
```java
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**");
    }
}
```

---

### 3. TenantAwareEntity — Base Mapped Superclass

All tenant-scoped entities extend `TenantAwareEntity` to inherit the `tenant_id` column:

```java
@MappedSuperclass
public abstract class TenantAwareEntity {

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
}

@Entity
@Table(name = "products")
public class Product extends TenantAwareEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;
    private String description;

    @Positive
    private Double price;
    private Integer stock = 0;
    private LocalDateTime createdAt = LocalDateTime.now();
}
```

**`@MappedSuperclass`** — JPA includes the superclass fields in the subclass table.
The `products` table has columns: `id`, `tenant_id`, `name`, `description`, `price`,
`stock`, `created_at`. No separate table for `TenantAwareEntity`.

---

### 4. Row-Level Filtering in Repository

Spring Data method names with `tenantId` parameters automatically generate the correct SQL:

```java
public interface ProductRepository extends JpaRepository<Product, Long> {

    // SELECT * FROM products WHERE tenant_id = ?
    List<Product> findByTenantId(String tenantId);

    // SELECT * FROM products WHERE id = ? AND tenant_id = ?
    Optional<Product> findByIdAndTenantId(Long id, String tenantId);

    // SELECT * FROM products WHERE tenant_id = ? AND LOWER(name) LIKE LOWER('%?%')
    List<Product> findByTenantIdAndNameContainingIgnoreCase(String tenantId, String name);

    boolean existsByIdAndTenantId(Long id, String tenantId);

    void deleteByIdAndTenantId(Long id, String tenantId);

    @Query("SELECT COUNT(p) FROM Product p WHERE p.tenantId = :tenantId")
    long countByTenantId(@Param("tenantId") String tenantId);
}
```

**Security guarantee:** Because `tenantId` is always a parameter to these queries (not
inferred from the entity state), the database enforces isolation — even if the service
layer has a bug, the SQL still has `AND tenant_id = 'acme-corp'`.

**Alternative — Hibernate `@Filter`:**
```java
// On entity — auto-added WHERE clause on every Hibernate query
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = String.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class Product extends TenantAwareEntity { ... }

// Enable the filter in a service or repository aspect:
Session session = entityManager.unwrap(Session.class);
session.enableFilter("tenantFilter").setParameter("tenantId", TenantContext.getTenantId());
```

The `@Filter` approach applies automatically without repeating `tenantId` in every method
name, but requires the filter to be enabled before every query.

---

### 5. Service Layer — Enforce Tenant Scope

The service layer reads from `TenantContext` and passes the tenant to every repository call.
If no tenant is set, it throws immediately (defensive programming).

```java
@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public List<Product> findAll() {
        return productRepository.findByTenantId(currentTenant());
    }

    public Product findById(Long id) {
        return productRepository.findByIdAndTenantId(id, currentTenant())
                .orElseThrow(() -> new NoSuchElementException(
                        "Product " + id + " not found for tenant " + currentTenant()));
    }

    @Transactional
    public Product create(String name, String description, Double price, Integer stock) {
        Product p = new Product(name, description, price, stock);
        p.setTenantId(currentTenant());   // ← inject tenant on write
        return productRepository.save(p);
    }

    @Transactional
    public void delete(Long id) {
        // existsByIdAndTenantId prevents cross-tenant deletion
        if (!productRepository.existsByIdAndTenantId(id, currentTenant())) {
            throw new NoSuchElementException("Product " + id + " not found for tenant " + currentTenant());
        }
        productRepository.deleteByIdAndTenantId(id, currentTenant());
    }

    private String currentTenant() {
        String tenant = TenantContext.getTenantId();
        if (tenant == null || tenant.isBlank()) {
            throw new IllegalStateException("No tenant set in TenantContext");
        }
        return tenant;
    }
}
```

---

### 6. Schema-per-Tenant Strategy (Overview)

Each tenant gets their own database schema. Hibernate's `CurrentTenantIdentifierResolver` and
`MultiTenantConnectionProvider` route each connection to the correct schema.

```java
// Resolve tenant identifier from TenantContext
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<String> {
    @Override
    public String resolveCurrentTenantIdentifier() {
        String tenant = TenantContext.getTenantId();
        return tenant != null ? tenant : "public";
    }
    @Override
    public boolean validateExistingCurrentSessions() { return true; }
}

// Route connections to the right schema
@Component
public class SchemaMultiTenantConnectionProvider
        extends AbstractDataSourceBasedMultiTenantConnectionProviderImpl<String> {

    @Override
    protected DataSource selectAnyDataSource() { return defaultDataSource; }

    @Override
    protected DataSource selectDataSource(String tenantIdentifier) {
        // Create schema lazily if needed
        ensureSchemaExists(tenantIdentifier);
        return DataSourceBuilder.create()
                .url("jdbc:postgresql://localhost:5432/multidb?currentSchema=" + tenantIdentifier)
                .build();
    }
}

// JPA config
spring.jpa.properties.hibernate.multiTenancy: SCHEMA
spring.jpa.properties.hibernate.tenant_identifier_resolver: <class>
spring.jpa.properties.hibernate.multi_tenant_connection_provider: <class>
```

**Flyway per-tenant migration:**
```java
@Component
public class TenantSchemaInitializer {
    // When a new tenant is created, run migrations for their schema:
    public void initTenant(String tenantId) {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .schemas(tenantId)
                .locations("classpath:db/migration/tenant")
                .load();
        flyway.migrate();
    }
}
```

---

### 7. Database-per-Tenant Strategy (Overview)

Each tenant has their own database. The `MultiTenantConnectionProvider` returns a different
`DataSource` per tenant — stored in a map (populated from config or a tenant registry table).

```java
@Component
public class DatabaseMultiTenantConnectionProvider
        extends AbstractDataSourceBasedMultiTenantConnectionProviderImpl<String> {

    private final Map<String, DataSource> tenantDataSources = new ConcurrentHashMap<>();

    // Register tenant data sources at startup or on-demand
    public void addTenantDataSource(String tenantId, String jdbcUrl) {
        DataSource ds = DataSourceBuilder.create()
                .url(jdbcUrl)
                .username("app")
                .password("secret")
                .build();
        tenantDataSources.put(tenantId, ds);
    }

    @Override
    protected DataSource selectDataSource(String tenantIdentifier) {
        DataSource ds = tenantDataSources.get(tenantIdentifier);
        if (ds == null) throw new IllegalArgumentException("Unknown tenant: " + tenantIdentifier);
        return ds;
    }
}
```

```yaml
spring.jpa.properties.hibernate.multiTenancy: DATABASE
multitenancy.strategy: database
```

---

### 8. Security — Extract Tenant from JWT

In production, the tenant identity should come from a **verified JWT claim**, not from an
arbitrary request header (which a client could spoof).

```java
@Component
public class JwtTenantExtractor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, ...) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            // Verify signature, extract claim
            Jwt jwt = jwtDecoder.decode(token);
            String tenantId = jwt.getClaimAsString("tenant_id");  // custom claim
            TenantContext.setTenantId(tenantId);
        }
        return true;
    }
}
```

**JWT with tenant claim:**
```json
{
  "sub": "user@acme-corp.com",
  "tenant_id": "acme-corp",
  "roles": ["USER"],
  "exp": 1700000000
}
```

This way, the tenant is bound to the **authenticated identity** — a user can only access
their own tenant, regardless of what header they set.

---

### 9. Testing Multi-Tenant Scenarios

Key scenarios to verify:
1. Tenant A cannot see Tenant B's data
2. Data created for Tenant A does not appear in Tenant B's list
3. Deleting data as Tenant A cannot delete Tenant B's data

```java
@SpringBootTest
class MultitenancyIntegrationTest {

    @Autowired ProductService productService;

    @AfterEach
    void cleanup() { TenantContext.clear(); }

    @Test
    void tenantA_cannotSee_tenantB_products() {
        // Create product as Tenant A
        TenantContext.setTenantId("tenant-a");
        productService.create("Widget A", null, 10.0, 5);

        // Create product as Tenant B
        TenantContext.setTenantId("tenant-b");
        productService.create("Widget B", null, 20.0, 3);

        // Tenant A only sees their own product
        TenantContext.setTenantId("tenant-a");
        List<Product> tenantAProducts = productService.findAll();
        assertThat(tenantAProducts).hasSize(1);
        assertThat(tenantAProducts.get(0).getName()).isEqualTo("Widget A");

        // Tenant B only sees their own product
        TenantContext.setTenantId("tenant-b");
        List<Product> tenantBProducts = productService.findAll();
        assertThat(tenantBProducts).hasSize(1);
        assertThat(tenantBProducts.get(0).getName()).isEqualTo("Widget B");
    }

    @Test
    void tenantA_cannotDelete_tenantB_product() {
        TenantContext.setTenantId("tenant-b");
        Product bProduct = productService.create("Only B's", null, 5.0, 1);

        TenantContext.setTenantId("tenant-a");
        assertThatThrownBy(() -> productService.delete(bProduct.getId()))
                .isInstanceOf(NoSuchElementException.class);
    }
}
```

---

## REST API Reference

**Base URL:** `http://localhost:8094/api`  
**Tenant header:** `X-Tenant-ID: <tenant-id>`

### Products

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/products` | List all products for the current tenant |
| `GET` | `/api/products/{id}` | Get product by ID (tenant-scoped) |
| `GET` | `/api/products/search?q=widget` | Search products by name |
| `POST` | `/api/products` | Create a product for the current tenant |
| `PUT` | `/api/products/{id}` | Update a product (tenant-scoped) |
| `DELETE` | `/api/products/{id}` | Delete a product (tenant-scoped) |
| `GET` | `/api/products/count` | Count products for the current tenant |

### Customers

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/customers` | List customers for the current tenant |
| `GET` | `/api/customers/{id}` | Get customer by ID (tenant-scoped) |
| `POST` | `/api/customers` | Create a customer |
| `DELETE` | `/api/customers/{id}` | Delete a customer |

### Example Requests

```bash
# Create product for Tenant A
curl -X POST http://localhost:8094/api/products \
  -H "X-Tenant-ID: acme-corp" \
  -H "Content-Type: application/json" \
  -d '{"name":"Widget A","price":10.99,"stock":100}'

# List Tenant A's products (only sees their own)
curl http://localhost:8094/api/products \
  -H "X-Tenant-ID: acme-corp"

# List Tenant B's products (completely separate)
curl http://localhost:8094/api/products \
  -H "X-Tenant-ID: globex-inc"

# Search products for Tenant A
curl "http://localhost:8094/api/products/search?q=widget" \
  -H "X-Tenant-ID: acme-corp"

# Cross-tenant access attempt — returns 404 (not 403)
# (Product 1 belongs to acme-corp — globex-inc cannot find it)
curl http://localhost:8094/api/products/1 \
  -H "X-Tenant-ID: globex-inc"
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run

```bash
cd 16-spring-multitenancy-masterclass
./mvnw spring-boot:run
```

Application starts on `http://localhost:8094`.

### Verify Tenant Isolation

```bash
# Set up data for two tenants
curl -X POST http://localhost:8094/api/products \
  -H "X-Tenant-ID: tenant-a" -H "Content-Type: application/json" \
  -d '{"name":"Tenant A Widget","price":10.0,"stock":5}'

curl -X POST http://localhost:8094/api/products \
  -H "X-Tenant-ID: tenant-b" -H "Content-Type: application/json" \
  -d '{"name":"Tenant B Widget","price":20.0,"stock":3}'

# Each tenant only sees their own data
curl http://localhost:8094/api/products -H "X-Tenant-ID: tenant-a"
# Returns: [{"name":"Tenant A Widget",...}]

curl http://localhost:8094/api/products -H "X-Tenant-ID: tenant-b"
# Returns: [{"name":"Tenant B Widget",...}]
```

---

## Configuration Reference

```yaml
server:
  port: 8094

multitenancy:
  default-tenant: public
  strategy: schema   # row-level | schema | database

spring:
  datasource:
    url: jdbc:h2:mem:multitenancydb;DB_CLOSE_DELAY=-1
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: false
```

### Production PostgreSQL Example

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/multitenancydb
    username: app
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate   # never create-drop in production
    properties:
      hibernate:
        multiTenancy: SCHEMA
        tenant_identifier_resolver: com.multitenancy.config.TenantIdentifierResolver
        multi_tenant_connection_provider: com.multitenancy.config.SchemaConnectionProvider
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| `TenantContext` | `TenantContext.java` | `InheritableThreadLocal` — child threads inherit tenant; always call `.clear()` in `afterCompletion` to prevent thread pool leakage |
| `TenantInterceptor` | `TenantInterceptor.java` | `HandlerInterceptor.preHandle()` extracts tenant before controller; `afterCompletion()` clears — runs even on exception |
| `@MappedSuperclass` | `TenantAwareEntity.java` | Superclass fields merged into subclass table — `tenant_id` column appears in every entity table |
| Row-level filtering | `ProductRepository.java` | Method name convention `findByTenantId` + `findByIdAndTenantId` — DB enforces isolation, not app logic |
| Service enforcement | `ProductService.java` | `currentTenant()` throws `IllegalStateException` if no tenant set — fast-fail prevents accidental cross-tenant access |
| Cross-tenant security | `ProductService.java` | `existsByIdAndTenantId` before delete — prevents Tenant A deleting Tenant B's row by ID |
| Hibernate `@Filter` | — | Alternative: auto-inject `WHERE tenant_id = ?` on every Hibernate query; must `enableFilter()` per session |
| Schema strategy | `application.yml` | `hibernate.multiTenancy=SCHEMA` + `CurrentTenantIdentifierResolver` + `MultiTenantConnectionProvider` |
| Flyway per-tenant | — | Run `Flyway.configure().schemas(tenantId)` at tenant onboarding — each schema has its own migration history |
| JWT tenant claim | `SecurityConfig.java` | Production: extract tenant from `tenant_id` JWT claim — not from a spoofable HTTP header |
| Test isolation | Integration tests | Manually set `TenantContext` before each assertion; clear in `@AfterEach` to isolate test tenants |
| Default tenant | `TenantInterceptor.java` | Fallback `"default"` tenant for requests with no header — useful for public endpoints |
