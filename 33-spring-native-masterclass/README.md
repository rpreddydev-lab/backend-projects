# 33 — Spring Native Masterclass

> **GraalVM Native Image compilation** — AOT hints, `RuntimeHintsRegistrar`, `@RegisterReflectionForBinding`, startup-time metrics, and producing a zero-JVM executable with `native-maven-plugin`.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 (GraalVM JDK 21 required for native build) |
| **Server port** | 8105 |
| **Database** | H2 in-memory (`nativedb`) |
| **Build tool** | Maven with `native-maven-plugin` (`-Pnative` profile) |
| **Key problem** | GraalVM native-image performs closed-world analysis — anything accessed via reflection at runtime must be declared upfront |
| **Why it matters** | 10-50× faster startup, ~60% lower memory vs JVM HotSpot — critical for serverless and container workloads |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [GraalVM Native Image — How It Works](#graalvm-native-image--how-it-works)
4. [RuntimeHintsRegistrar — Manual Hints](#runtimehintsregistrar--manual-hints)
5. [NativeConfig — Declarative AOT Hints](#nativeconfig--declarative-aot-hints)
6. [NativeStartupListener — Startup Metrics](#nativestartuplistener--startup-metrics)
7. [Domain Model & JPA in Native Image](#domain-model--jpa-in-native-image)
8. [Native Maven Plugin & Build Profiles](#native-maven-plugin--build-profiles)
9. [API Reference](#api-reference)
10. [Running the Application](#running-the-application)
11. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────┐
│                     BUILD TIME (AOT Phase)                           │
│                                                                       │
│  Maven -Pnative native:compile                                        │
│       │                                                               │
│       ▼                                                               │
│  Spring AOT Processor                                                 │
│  ┌─────────────────────────────────────────────────────────────┐     │
│  │  1. Scans @SpringBootApplication context                     │     │
│  │  2. Calls RuntimeHintsRegistrar.registerHints()              │     │
│  │  3. Processes @RegisterReflectionForBinding                  │     │
│  │  4. Generates reflection-config.json / proxy-config.json     │     │
│  │  5. Generates Java source for bean factory methods (no CGLIB)│     │
│  └─────────────────────────────────────────────────────────────┘     │
│       │                                                               │
│       ▼                                                               │
│  GraalVM native-image tool                                            │
│  ┌─────────────────────────────────────────────────────────────┐     │
│  │  Closed-World Analysis → single native executable            │     │
│  └─────────────────────────────────────────────────────────────┘     │
└─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼  (native binary ~50 MB)
┌─────────────────────────────────────────────────────────────────────┐
│                     RUNTIME (No JVM)                                  │
│                                                                       │
│  ./target/33-spring-native-masterclass   (< 100 ms startup)          │
│                                                                       │
│  ┌─────────────┐   ┌──────────────────┐   ┌──────────────────────┐  │
│  │  HTTP :8105  │──▶│  ProductController│──▶│   ProductService     │  │
│  │             │   │  OrderController  │   │   OrderService       │  │
│  └─────────────┘   └──────────────────┘   └──────────┬───────────┘  │
│                                                        │              │
│                    ┌───────────────────────────────────▼──────────┐  │
│                    │  H2 (nativedb) via Hibernate (no ByteBuddy)  │  │
│                    └─────────────────────────────────────────────┘  │
│                                                                       │
│  NativeStartupListener logs:                                          │
│    Runtime  : GraalVM Native Image                                    │
│    Uptime   : 42 ms                                                   │
└─────────────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
33-spring-native-masterclass/
├── pom.xml                                  # native-maven-plugin -Pnative profile
└── src/main/java/com/native2/
    ├── SpringNativeApplication.java         # @ImportRuntimeHints entry point
    ├── hints/
    │   ├── NativeRuntimeHints.java          # RuntimeHintsRegistrar implementation
    │   └── NativeConfig.java                # @Configuration + @RegisterReflectionForBinding
    ├── listener/
    │   └── NativeStartupListener.java       # Logs startup time + runtime kind
    ├── domain/
    │   ├── Product.java                     # @Entity (needs reflection hints)
    │   ├── Order.java                       # @Entity with @OneToMany items
    │   ├── OrderItem.java                   # @Entity with @ManyToOne to Order+Product
    │   └── OrderStatus.java                 # enum (STRING mapping)
    ├── api/
    │   ├── ProductController.java           # /api/products CRUD
    │   ├── OrderController.java             # /api/orders CRUD + status patch
    │   ├── GlobalExceptionHandler.java      # RFC-7807 ProblemDetail
    │   └── dto/
    │       ├── ProductRequest.java          # Input DTO
    │       ├── ProductResponse.java         # Output DTO (static from())
    │       ├── OrderRequest.java            # Input DTO with nested items
    │       ├── OrderResponse.java           # Output DTO
    │       ├── OrderItemRequest.java        # Line-item input
    │       └── OrderItemResponse.java       # Line-item output
    ├── service/
    │   ├── ProductService.java
    │   └── OrderService.java
    └── repository/
        ├── ProductRepository.java
        └── OrderRepository.java
```

---

## GraalVM Native Image — How It Works

### JVM vs Native Image

| Characteristic | JVM (HotSpot) | GraalVM Native Image |
|---------------|---------------|----------------------|
| Compilation | JIT at runtime | AOT at build time |
| Startup time | ~2,000 ms | ~50–100 ms |
| Memory footprint | ~200–400 MB RSS | ~50–120 MB RSS |
| Dynamic reflection | Fully supported | Must be declared upfront |
| CGLIB proxies | Supported | Not supported (use interface proxies or Spring AOT substitution) |
| Build time | Seconds | 2–10 minutes |
| Docker image size | ~300 MB + JRE | ~80 MB (distroless) |

### Spring AOT Processing

Spring Boot 3.x includes a built-in **AOT processor** that runs during `mvn -Pnative native:compile`:

1. **Bean factory generation** — generates Java code for `ApplicationContext` initialization instead of using CGLIB/reflection at runtime
2. **Hint collection** — calls all `RuntimeHintsRegistrar` implementations
3. **Configuration processing** — evaluates `@Conditional` beans statically
4. **Proxy generation** — creates interface-based proxies ahead of time

---

## RuntimeHintsRegistrar — Manual Hints

`NativeRuntimeHints.java` is the programmatic way to tell GraalVM what needs reflection:

```java
public class NativeRuntimeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {

        // ── Domain entities ─────────────────────────────────────────────────
        registerEntity(hints, Product.class);
        registerEntity(hints, Order.class);
        registerEntity(hints, OrderItem.class);

        // Enum: needs method access (name(), ordinal()) + declared fields
        hints.reflection().registerType(OrderStatus.class,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.DECLARED_FIELDS);

        // ── API DTOs ────────────────────────────────────────────────────────
        registerDto(hints, ProductRequest.class);
        registerDto(hints, ProductResponse.class);
        registerDto(hints, OrderRequest.class);
        registerDto(hints, OrderResponse.class);
        registerDto(hints, OrderItemRequest.class);
        registerDto(hints, OrderItemResponse.class);

        // ── Classpath resources ─────────────────────────────────────────────
        hints.resources().registerPattern("data.sql");
        hints.resources().registerPattern("application.yml");
        hints.resources().registerPattern("native-hints/**");
    }

    /** Entities need full reflection: field access (Hibernate), constructors, methods */
    private void registerEntity(RuntimeHints hints, Class<?> type) {
        hints.reflection().registerType(type,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS,
                MemberCategory.DECLARED_FIELDS);
    }

    /** DTOs need constructors (Jackson instantiation) + methods (getters/setters) */
    private void registerDto(RuntimeHints hints, Class<?> type) {
        hints.reflection().registerType(type,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS,
                MemberCategory.DECLARED_FIELDS);
    }
}
```

### MemberCategory Values

| `MemberCategory` | What it enables |
|-----------------|-----------------|
| `INVOKE_PUBLIC_METHODS` | Call public methods via reflection (Jackson getters) |
| `INVOKE_DECLARED_METHODS` | Call all methods including private |
| `INVOKE_PUBLIC_CONSTRUCTORS` | Instantiate via public `new` via reflection |
| `INVOKE_DECLARED_CONSTRUCTORS` | Instantiate via any constructor (Hibernate `protected Order()`) |
| `DECLARED_FIELDS` | Read/write fields (Hibernate field-based access, Jackson) |
| `PUBLIC_FIELDS` | Read/write public fields only |

### Resource Hints

```java
// Include classpath resources in native image filesystem
hints.resources().registerPattern("data.sql");          // exact file
hints.resources().registerPattern("native-hints/**");   // directory pattern
hints.resources().registerPattern("*.properties");      // wildcard
```

### Proxy Hints (JDK Proxies)

```java
// Register interface-based proxy (Spring AOP, @Transactional on interfaces)
hints.proxies().registerJdkProxy(MyService.class);

// Register CGLIB-style subclass proxy (rarely needed — Spring avoids these)
hints.proxies().registerClassProxy(ConcreteClass.class);
```

---

## NativeConfig — Declarative AOT Hints

`NativeConfig.java` provides two complementary annotations:

```java
@Configuration
@ImportRuntimeHints(NativeRuntimeHints.class)        // (1)
@RegisterReflectionForBinding({                       // (2)
        Product.class,
        Order.class,
        OrderItem.class,
        OrderStatus.class,
        ProductRequest.class,
        ProductResponse.class,
        OrderRequest.class,
        OrderResponse.class,
        OrderItemRequest.class,
        OrderItemResponse.class
})
public class NativeConfig {
    // No bean definitions — pure AOT metadata class
}
```

| Annotation | Purpose |
|-----------|---------|
| `@ImportRuntimeHints(NativeRuntimeHints.class)` | Registers the `RuntimeHintsRegistrar` implementation with the AOT processor — alternative to putting it on `@SpringBootApplication` |
| `@RegisterReflectionForBinding` | Declarative shortcut: Spring AOT auto-registers all listed classes with all `MemberCategory` values needed for Jackson serialization/deserialization |

> **Note:** Both annotations serve overlapping purposes here. In production code, pick one approach. `@RegisterReflectionForBinding` is simpler for DTOs; `RuntimeHintsRegistrar` gives fine-grained control.

### On `@SpringBootApplication`

The main class also declares `@ImportRuntimeHints` directly — this is the most common pattern:

```java
@SpringBootApplication
@ImportRuntimeHints(NativeRuntimeHints.class)
public class SpringNativeApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringNativeApplication.class, args);
    }
}
```

---

## NativeStartupListener — Startup Metrics

```java
@Component
public class NativeStartupListener
        implements ApplicationListener<ApplicationReadyEvent> {

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        long uptimeMs = runtimeMXBean.getUptime();   // ms since process start

        String imageKind = isNativeImage()
                ? "GraalVM Native Image"
                : "JVM (HotSpot)";

        log.info("=============================================================");
        log.info("  Spring Native Masterclass started");
        log.info("  Runtime  : {}", imageKind);
        log.info("  Uptime   : {} ms", uptimeMs);
        log.info("  Java     : {}", System.getProperty("java.version"));
        log.info("=============================================================");
    }

    /** GraalVM sets this system property automatically at native-image runtime */
    private boolean isNativeImage() {
        return System.getProperty("org.graalvm.nativeimage.imagecode") != null;
    }
}
```

### Detection Strategy

| Property | Set by | Value |
|---------|--------|-------|
| `org.graalvm.nativeimage.imagecode` | GraalVM runtime | `"runtime"` inside native binary |
| `org.graalvm.nativeimage.imagecode` | GraalVM build | `"buildtime"` during `native-image` compilation |
| Not set | JVM HotSpot | `null` |

**Expected output — JVM mode (~2000 ms):**
```
  Runtime  : JVM (HotSpot)
  Uptime   : 1847 ms
  Java     : 21.0.2
```

**Expected output — Native mode (~50 ms):**
```
  Runtime  : GraalVM Native Image
  Uptime   : 47 ms
  Java     : 21.0.2
```

---

## Domain Model & JPA in Native Image

### JPA-Specific Native Considerations

```java
@Entity
@Table(name = "products")
public class Product {
    // GraalVM CANNOT discover @Entity classes by classpath scanning at runtime.
    // Spring AOT scans them at BUILD time and generates static metadata.
    // This means all @Entity classes must be on the compile classpath.

    protected Product() {}  // Hibernate needs this constructor via reflection
                             // → registered via INVOKE_DECLARED_CONSTRUCTORS

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Positive
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
    // BigDecimal ↔ SQL DECIMAL works natively — no custom converter needed
    ...
}
```

### Order with OneToMany

```java
@Entity
@Table(name = "orders")
public class Order {

    @Enumerated(EnumType.STRING)          // enum stored as VARCHAR
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    @OneToMany(mappedBy = "order",
               cascade = CascadeType.ALL,
               orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
        recalculateTotal();              // domain logic keeps total in sync
    }

    public void recalculateTotal() {
        totalAmount = items.stream()
            .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
```

### Hibernate in Native Image

| Feature | JVM | Native Image |
|---------|-----|-------------|
| ByteBuddy proxy for lazy loading | ✅ | ❌ (must use `@LazyToOne(NO_PROXY)` or eager) |
| CGLIB enhancement | ✅ | ❌ (Spring AOT generates alternatives) |
| Dynamic class generation | ✅ | ❌ |
| Spring Data repositories | ✅ | ✅ (AOT generates proxy code statically) |
| HQL/JPQL queries | ✅ | ✅ |
| Native SQL | ✅ | ✅ |

---

## Native Maven Plugin & Build Profiles

### `pom.xml` — Native Profile

```xml
<profiles>
    <profile>
        <id>native</id>
        <build>
            <plugins>
                <plugin>
                    <groupId>org.graalvm.buildtools</groupId>
                    <artifactId>native-maven-plugin</artifactId>
                    <!-- version managed by spring-boot-starter-parent -->
                </plugin>
            </plugins>
        </build>
    </profile>
</profiles>
```

The `spring-boot-starter-parent` (3.2.3) manages `native-maven-plugin` version and provides:
- Spring AOT Maven plugin goal (`spring-boot:process-aot`)
- Surefire configuration for `@NativeTest`
- Native compilation flags

### Build Commands

```bash
# 1 — Run as regular JVM app (fast, for development)
mvn spring-boot:run

# 2 — Run tests on JVM
mvn test

# 3 — Build native image (requires GraalVM JDK 21)
mvn -Pnative native:compile

# 4 — Run the native binary
./target/33-spring-native-masterclass

# 5 — Run native tests (slower — compiles test code to native)
mvn -Pnative test

# 6 — Build Docker image with native binary (Buildpacks)
mvn -Pnative spring-boot:build-image
```

### GraalVM Installation (SDKMAN)

```bash
sdk install java 21.0.2-graalce   # GraalVM Community Edition for Java 21
sdk use java 21.0.2-graalce
java -version
# openjdk version "21.0.2" 2024-01-16
# OpenJDK Runtime Environment GraalVM CE 21.0.2+13.1
```

### AOT Source Generation

Before calling `native-image`, the plugin runs `spring-boot:process-aot` which outputs:
```
target/spring-aot/main/sources/    ← generated Java source (bean factory)
target/spring-aot/main/resources/  ← reflection-config.json, resource-config.json
target/spring-aot/main/classes/    ← compiled AOT classes
```

---

## API Reference

### Products

| Method | URL | Description | Body |
|--------|-----|-------------|------|
| `GET` | `/api/products` | List all products | — |
| `GET` | `/api/products/{id}` | Get product by ID | — |
| `GET` | `/api/products/active` | Active products only | — |
| `GET` | `/api/products/category/{cat}` | Filter by category | — |
| `POST` | `/api/products` | Create product | `ProductRequest` |
| `PUT` | `/api/products/{id}` | Update product | `ProductRequest` |
| `DELETE` | `/api/products/{id}` | Delete product | — |

### Orders

| Method | URL | Description | Body |
|--------|-----|-------------|------|
| `GET` | `/api/orders` | List all orders | — |
| `GET` | `/api/orders/{id}` | Get order by ID | — |
| `GET` | `/api/orders/customer/{email}` | Orders by customer email | — |
| `GET` | `/api/orders/status/{status}` | Orders by status | — |
| `POST` | `/api/orders` | Place new order | `OrderRequest` |
| `PATCH` | `/api/orders/{id}/status?status=` | Update order status | — |
| `DELETE` | `/api/orders/{id}` | Cancel order | — |

### cURL Examples

```bash
# Create a product
curl -s -X POST http://localhost:8105/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Laptop Pro",
    "description": "High-performance laptop",
    "price": 1299.99,
    "stockQuantity": 50,
    "category": "Electronics"
  }' | jq .

# Get active products
curl -s http://localhost:8105/api/products/active | jq .

# Place an order
curl -s -X POST http://localhost:8105/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerName": "Jane Doe",
    "customerEmail": "jane@example.com",
    "items": [
      { "productId": 1, "quantity": 2 }
    ]
  }' | jq .

# Advance order to CONFIRMED status
curl -s -X PATCH "http://localhost:8105/api/orders/1/status?status=CONFIRMED" | jq .

# Get orders by customer
curl -s "http://localhost:8105/api/orders/customer/jane@example.com" | jq .

# Check actuator health
curl -s http://localhost:8105/actuator/health | jq .
```

### Error Response (RFC-7807 ProblemDetail)

```json
{
  "type": "about:blank",
  "title": "Resource Not Found",
  "status": 404,
  "detail": "Product with id 99 not found",
  "instance": "/api/products/99"
}
```

---

## Running the Application

### JVM Mode (Development)

```bash
cd 33-spring-native-masterclass
mvn spring-boot:run
# Startup: ~2000 ms
# Log: Runtime : JVM (HotSpot)
```

### Native Image Mode (Production)

```bash
# Prerequisites: GraalVM JDK 21 on PATH
cd 33-spring-native-masterclass

# Build (~5 min on M2 Mac)
mvn -Pnative native:compile -DskipTests

# Run native binary
./target/33-spring-native-masterclass
# Startup: ~50 ms
# Log: Runtime : GraalVM Native Image
```

### Docker Native Image (Buildpacks)

```bash
# Build container with native binary using Paketo Buildpacks
mvn -Pnative spring-boot:build-image -DskipTests

# Run container
docker run --rm -p 8105:8105 33-spring-native-masterclass:0.0.1-SNAPSHOT
```

### application.yml

```yaml
server:
  port: 8105

spring:
  application:
    name: spring-native-masterclass
  datasource:
    url: jdbc:h2:mem:nativedb
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: true
  h2:
    console:
      enabled: true
```

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **Closed-world analysis** | GraalVM scans all reachable code at build time; anything not reachable is excluded from the binary |
| 2 | **RuntimeHintsRegistrar** | Programmatic way to register reflection, resource, and proxy hints; registered via `@ImportRuntimeHints` |
| 3 | **MemberCategory** | Controls granularity: `INVOKE_PUBLIC_METHODS` < `INVOKE_DECLARED_METHODS`; only register what you need to minimize binary size |
| 4 | **@RegisterReflectionForBinding** | Declarative shortcut for Jackson-serializable types; equivalent to registering all member categories needed for serialization |
| 5 | **Spring AOT** | Spring's built-in AOT processor (runs before `native-image`) generates static bean factory code, eliminating CGLIB proxies |
| 6 | **@ImportRuntimeHints** | Can go on `@SpringBootApplication` or any `@Configuration` class — tells Spring AOT to run the registrar |
| 7 | **native-maven-plugin** | Activated via `-Pnative` Maven profile; orchestrates `process-aot` → `native:compile` → binary output |
| 8 | **Startup time detection** | `org.graalvm.nativeimage.imagecode` system property set automatically in native binary — use to detect runtime mode |
| 9 | **JPA in native** | All `@Entity` classes discovered at build time by AOT; `protected` no-arg constructors need `INVOKE_DECLARED_CONSTRUCTORS` hint |
| 10 | **Resource hints** | Classpath resources (SQL files, YAML configs) must be explicitly registered via `hints.resources().registerPattern()` |
| 11 | **No ByteBuddy/CGLIB** | Native image cannot generate classes at runtime; Spring Data repository proxies are generated as Java source by AOT |
| 12 | **ProblemDetail** | RFC-7807 standard error format — stable API surface that AOT can resolve without dynamic reflection |
| 13 | **Build time vs run time** | Native build is expensive (minutes); running is instant — ideal for serverless (AWS Lambda, Google Cloud Run) |
| 14 | **Testing native** | `@NativeTest` compiles tests to native and runs them — catches hint gaps that unit tests on JVM miss |
