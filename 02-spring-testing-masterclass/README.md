# 02 — Spring Boot Testing Masterclass

## What Is This Project?

A comprehensive Spring Boot reference app demonstrating **every major testing strategy** used in real-world applications. It implements a small e-commerce domain (Users, Products, Orders) as the subject under test, then covers that domain with eight distinct test types ranging from isolated unit tests to consumer-driven contract tests.

Every test class has detailed Javadoc explaining **why** it is written this way, what it loads from the Spring context, and what traps it avoids — making this a learning resource you read as much as you run.

## Why Does It Exist?

Most developers know how to write basic JUnit tests but struggle with:

| Common problem | Solution shown here |
|---|---|
| Testing business logic without Spring Boot startup overhead | Mockito unit tests (`@ExtendWith(MockitoExtension.class)`) |
| Testing controller JSON/validation/security without a real DB | `@WebMvcTest` slice |
| Testing repository queries without a full context | `@DataJpaTest` slice |
| Full end-to-end HTTP flows in CI (no Docker required) | `@SpringBootTest` + RestAssured + H2 |
| Testing code that calls external APIs (third-party, weather service) | WireMock stubs |
| Testing asynchronous `@Async` methods | Awaitility |
| Preventing breaking API changes between producer and consumer | Spring Cloud Contract (CDC) |
| Testing with a real database engine (not H2) | Testcontainers + PostgreSQL |

After studying this project a developer understands which test type to reach for in every situation and how much of the Spring context each type loads.

## How Is It Implemented?

Eight test strategies map to eight different parts of the testing pyramid:

```
                           ┌─────────────────────────┐
                           │  Contract (CDC)          │  Fewest, slowest, most confidence
                           ├─────────────────────────┤
                           │  Integration + RestAssured│
                           ├─────────────────────────┤
                           │  @WebMvcTest             │
                           ├─────────────────────────┤
                           │  @DataJpaTest            │
                           ├─────────────────────────┤
                           │  WireMock (HTTP stubs)   │
                           ├─────────────────────────┤
                           │  Awaitility (async)      │
                           ├─────────────────────────┤
                           │  Unit tests + Mockito    │  Most, fastest, most isolation
                           └─────────────────────────┘
```

Each test class is its own lesson. The production code is deliberately simple so the focus stays on the testing technique.

---

## Table of Contents
1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Domain Model](#domain-model)
4. [Test Strategies — Detailed Breakdown](#test-strategies--detailed-breakdown)
   - [1. Unit Tests — Mockito](#1-unit-tests--mockito)
   - [2. Web Layer Slice — @WebMvcTest](#2-web-layer-slice--webmvctest)
   - [3. Repository Slice — @DataJpaTest](#3-repository-slice--datajpatest)
   - [4. Integration Tests — RestAssured](#4-integration-tests--restassured)
   - [5. WireMock — External HTTP Stubs](#5-wiremock--external-http-stubs)
   - [6. Awaitility — Async Testing](#6-awaitility--async-testing)
   - [7. Spring Cloud Contract — CDC](#7-spring-cloud-contract--cdc)
5. [REST API Reference](#rest-api-reference)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-web` | REST API, Tomcat |
| `spring-boot-starter-data-jpa` | JPA/Hibernate |
| `spring-boot-starter-security` | HTTP Basic auth (so security is in tests) |
| `h2` | In-memory DB for tests |
| `spring-boot-starter-test` | JUnit 5, Mockito, AssertJ, MockMvc |
| `wiremock-spring-boot` 3.x | Auto-starts WireMock server, `@EnableWireMock` |
| `rest-assured` 5.x | Fluent HTTP client for integration tests |
| `awaitility` 4.x | Polling assertions for async methods |
| `spring-cloud-contract-stub-runner` | Consumer-side CDC |
| `spring-cloud-contract-maven-plugin` | Producer-side: generates tests from contracts |

| Property | Value |
|---|---|
| **Port** | `8080` |
| **Java** | 21 |
| **Spring Boot** | 3.2.3 |
| **Package** | `com.testing` |

---

## Project Structure

```
src/
├── main/java/com/testing/
│   ├── SpringTestingApplication.java
│   ├── SecurityConfig.java               # HTTP Basic auth for test support
│   ├── client/
│   │   └── WeatherClient.java            # RestClient → external weather API (stub target)
│   ├── controller/
│   │   ├── ProductController.java        # /api/products
│   │   ├── OrderController.java          # /api/orders
│   │   └── UserController.java           # /api/users
│   ├── dto/                              # Request/Response records
│   ├── entity/
│   │   ├── User.java
│   │   ├── Product.java
│   │   ├── Order.java
│   │   └── OrderItem.java
│   ├── exception/
│   │   └── GlobalExceptionHandler.java   # 404/409/400 error responses
│   ├── repository/
│   │   ├── ProductRepository.java
│   │   ├── OrderRepository.java
│   │   └── UserRepository.java
│   └── service/
│       ├── OrderService.java             # Business rules: stock check, notification
│       ├── ProductService.java
│       ├── UserService.java
│       └── NotificationService.java      # @Async — sends notifications on thread pool
│
└── test/java/com/testing/
    ├── service/
    │   ├── OrderServiceTest.java              # ① Mockito unit tests
    │   ├── ProductServiceTest.java            # ① Mockito unit tests
    │   └── NotificationServiceAwaitilityTest.java  # ⑥ Awaitility async
    ├── controller/
    │   └── ProductControllerWebMvcTest.java   # ② @WebMvcTest
    ├── repository/
    │   └── ProductRepositoryDataJpaTest.java  # ③ @DataJpaTest
    ├── integration/
    │   └── OrderIntegrationTest.java          # ④ RestAssured full-stack
    ├── client/
    │   └── WeatherClientWireMockTest.java     # ⑤ WireMock HTTP stubs
    └── contract/
        ├── OrderContractBase.java             # ⑦ CDC producer base class
        └── OrderContractConsumerTest.java     # ⑦ CDC consumer test

src/test/resources/contracts/
    └── order/
        └── shouldReturnOrderById.groovy       # Contract DSL
```

---

## Domain Model

```
User
  └── id, name, email

Product
  └── id, name, price, stockQuantity

Order ──(1:N)──► OrderItem ──(N:1)──► Product
  └── user (ManyToOne)
  └── status: PENDING | CONFIRMED | SHIPPED | DELIVERED | CANCELLED
  └── totalAmount, createdAt
```

`NotificationService` — simulates an `@Async` notification (100ms sleep) appended to an in-memory list. Used to demonstrate Awaitility.

---

## Test Strategies — Detailed Breakdown

### 1. Unit Tests — Mockito

**File:** `service/OrderServiceTest.java`, `service/ProductServiceTest.java`

**What loads:** Nothing from Spring. Pure JVM test — no context startup, no DB.

**When to use:** Testing business rules in a service — stock validation, calculations, side effects.

```java
@ExtendWith(MockitoExtension.class)   // Mockito only — no Spring
class OrderServiceTest {

    @Mock OrderRepository orderRepository;
    @Mock ProductRepository productRepository;
    @Mock NotificationService notificationService;   // verify it's called
    @InjectMocks OrderService orderService;          // inject mocks into real service

    @Test
    void create_withValidRequest_savesOrderAndSendsNotification() {
        // given
        given(productRepository.findById(10L)).willReturn(Optional.of(laptop));
        given(orderRepository.save(any())).willAnswer(inv -> { ... });

        // when
        var result = orderService.create(request);

        // then
        assertThat(result.totalAmount()).isEqualByComparingTo("1999.98");
        then(notificationService).should().notifyOrderCreated(100L, "alice@example.com");
    }

    @Test
    void create_whenInsufficientStock_throwsException() {
        laptop.setStockQuantity(1);  // only 1 in stock, requesting 3
        given(productRepository.findById(10L)).willReturn(Optional.of(laptop));

        assertThatThrownBy(() -> orderService.create(requestForThree))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Insufficient stock");
    }
}
```

**Key techniques:** `@Mock`, `@InjectMocks`, `given()/willReturn()`, `then().should()`, `@Nested` for grouping, `@BeforeEach` setup.

---

### 2. Web Layer Slice — `@WebMvcTest`

**File:** `controller/ProductControllerWebMvcTest.java`

**What loads:** Web layer only — controllers, filters, exception handler, security config. **No database, no services.** Service is replaced by `@MockBean`.

**When to use:** Testing JSON serialization, HTTP status codes, validation errors, security rules — without starting the full context.

```java
@WebMvcTest(ProductController.class)   // loads ONLY ProductController + web config
class ProductControllerWebMvcTest {

    @Autowired MockMvc mockMvc;           // provided by WebMvcTest
    @Autowired ObjectMapper objectMapper;
    @MockBean ProductService productService;   // real service replaced with mock

    @Test
    @WithMockUser                        // injects a mock principal — no real login
    void getAll_returns200WithProducts() throws Exception {
        given(productService.findAll()).willReturn(List.of(
            new ProductResponse(1L, "Laptop", new BigDecimal("999.99"), 10)
        ));

        mockMvc.perform(get("/api/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Laptop"))
            .andExpect(jsonPath("$[0].price").value(999.99));
    }

    @Test
    @WithMockUser
    void create_withInvalidRequest_returns400() throws Exception {
        // Empty name and negative price → Bean Validation fires
        var badRequest = new ProductRequest("", new BigDecimal("-1"), 5);

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badRequest))
                .with(csrf()))
            .andExpect(status().isBadRequest());
    }
}
```

**Key techniques:** `@WebMvcTest`, `@MockBean`, `MockMvc`, `@WithMockUser`, `.andExpect(jsonPath(...))`, `.with(csrf())`.

---

### 3. Repository Slice — `@DataJpaTest`

**File:** `repository/ProductRepositoryDataJpaTest.java`

**What loads:** JPA layer only — entities, repositories, H2. No web, no services, no security. Each test runs in a transaction that is **rolled back** automatically — clean DB for every test.

**When to use:** Testing custom query methods, `@Query`, derived queries — against a real SQL engine.

```java
@DataJpaTest   // loads: H2, JPA repositories, entity scan — NOTHING ELSE
class ProductRepositoryDataJpaTest {

    @Autowired ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.save(new Product("Laptop Pro", new BigDecimal("1299.99"), 10));
        productRepository.save(new Product("Wireless Mouse", new BigDecimal("49.99"), 100));
    }

    @Test
    void findByPriceLessThanEqual_returnsMatchingProducts() {
        var cheap = productRepository.findByPriceLessThanEqual(new BigDecimal("50.00"));
        assertThat(cheap).hasSize(1)
            .extracting(Product::getName)
            .containsExactly("Wireless Mouse");
    }
}
```

**Key techniques:** `@DataJpaTest`, `@Autowired` repository, auto transaction rollback, `assertThat(...).extracting(...)`.

---

### 4. Integration Tests — RestAssured

**File:** `integration/OrderIntegrationTest.java`

**What loads:** Full Spring context, embedded Tomcat on a random port, H2 in-memory DB. **No mocks.** Real HTTP requests, real JPA, real security.

**When to use:** End-to-end business flows — create a user, create a product, place an order, verify the response.

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OrderIntegrationTest {

    @LocalServerPort int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.authentication = RestAssured.preemptive().basic("user", "password");
    }

    @Test
    void createOrder_withValidData_returns201WithOrderDetails() {
        long userId    = createUser("Alice", "alice@test.com");    // real HTTP POST
        long productId = createProduct("Laptop", new BigDecimal("999.99"), 10);

        given()
            .contentType(ContentType.JSON)
            .body(new OrderRequest(userId, List.of(new OrderItemRequest(productId, 2))))
        .when()
            .post("/api/orders")
        .then()
            .statusCode(201)
            .body("status", equalTo("PENDING"))
            .body("totalAmount", equalTo(1999.98f));
    }
}
```

**Key techniques:** `@SpringBootTest(RANDOM_PORT)`, `@LocalServerPort`, RestAssured `given/when/then`, Hamcrest matchers.

---

### 5. WireMock — External HTTP Stubs

**File:** `client/WeatherClientWireMockTest.java`

**What loads:** Full Spring context (NONE web env). WireMock server started automatically on a random port. `weather.api.base-url` property overridden to point at WireMock.

**When to use:** Testing a `RestClient`/`RestTemplate`/`WebClient` that calls an external service — stub the HTTP server, verify the exact request was made.

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnableWireMock({
    @ConfigureWireMock(name = "weather-service", property = "weather.api.base-url")
})
class WeatherClientWireMockTest {

    @InjectWireMock("weather-service") WireMockServer wireMock;
    @Autowired WeatherClient weatherClient;

    @Test
    void getWeather_london_returnsResponse() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
            .withQueryParam("city", equalTo("London"))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {"city":"London","temperature":15.5,"description":"Partly cloudy"}
                """)
            )
        );

        WeatherResponse response = weatherClient.getWeather("London");

        assertThat(response.city()).isEqualTo("London");
        assertThat(response.temperature()).isEqualTo(15.5);
        wireMock.verify(getRequestedFor(urlPathEqualTo("/v1/weather"))
            .withQueryParam("city", equalTo("London")));
    }

    @Test
    void getWeather_whenServiceReturns500_throwsException() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/weather"))
            .willReturn(serverError())    // 500 Internal Server Error
        );

        assertThatThrownBy(() -> weatherClient.getWeather("London"))
            .isInstanceOf(RuntimeException.class);
    }
}
```

**Key techniques:** `@EnableWireMock`, `@ConfigureWireMock`, `@InjectWireMock`, `stubFor()`, `aResponse()`, `verify(getRequestedFor(...))`.

---

### 6. Awaitility — Async Testing

**File:** `service/NotificationServiceAwaitilityTest.java`

**What loads:** Full Spring context (NONE web env). Real `@Async` thread pool — `@EnableAsync` on main class.

**When to use:** Asserting the result of any `@Async` method, background task, event listener, or scheduled task. `Thread.sleep()` is fragile; Awaitility polls until the condition is met.

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class NotificationServiceAwaitilityTest {

    @Autowired NotificationService notificationService;

    @Test
    void notifyOrderCreated_eventuallyAddsNotification() {
        notificationService.notifyOrderCreated(1L, "user@example.com");

        // DO NOT assert immediately — the async thread hasn't finished
        // assertThat(notificationService.getSentNotifications()).hasSize(1);  ← WRONG, will fail

        // Awaitility polls every 100ms, for up to 3 seconds:
        await()
            .atMost(3, TimeUnit.SECONDS)
            .pollInterval(100, TimeUnit.MILLISECONDS)
            .untilAsserted(() ->
                assertThat(notificationService.getSentNotifications())
                    .hasSize(1)
                    .first()
                    .satisfies(n -> {
                        assertThat(n.orderId()).isEqualTo(1L);
                        assertThat(n.email()).isEqualTo("user@example.com");
                    })
            );
    }
}
```

**Key techniques:** `await().atMost(...).untilAsserted(...)`, `pollInterval()`, `conditionEvaluationListener()` for debugging.

---

### 7. Spring Cloud Contract — CDC

**Files:** `contract/OrderContractBase.java`, `contract/OrderContractConsumerTest.java`, `src/test/resources/contracts/order/shouldReturnOrderById.groovy`

**What it is:** Consumer-Driven Contract Testing. The consumer (a separate service) defines a contract (Groovy DSL) describing the API it depends on. The producer (this app) generates and runs a test from that contract. If the producer breaks the contract, the build fails.

**Contract DSL:**
```groovy
// contracts/order/shouldReturnOrderById.groovy
Contract.make {
    description "should return order by id"
    request {
        method GET()
        url "/api/orders/1"
        headers { header(authorization(), regex("Basic .*")) }
    }
    response {
        status OK()
        headers { contentType(applicationJson()) }
        body([
            id: 1,
            status: "PENDING",
            totalAmount: $(consumer(anyNumber()), producer(1999.98))
        ])
    }
}
```

**Producer side** — plugin generates a test class that extends `OrderContractBase`:
```java
// Generated test (you never write this):
class ContractVerifierTest extends OrderContractBase {
    @Test
    void validate_shouldReturnOrderById() {
        // Makes the exact request defined in the contract
        // Asserts the response matches the contract
        // This test FAILS if OrderController changes its response shape
    }
}
```

**Consumer side** — `OrderContractConsumerTest` uses the published stub JAR:
```java
@SpringBootTest
@AutoConfigureStubRunner(
    ids = "com.testing:spring-testing-masterclass:+:stubs:8100",
    stubsMode = StubRunnerProperties.StubsMode.LOCAL
)
class OrderContractConsumerTest {
    // Tests that the consumer correctly calls the producer's API
    // WireMock stub is auto-started from the contract — no live producer needed
}
```

**Key techniques:** Contract DSL (Groovy), `spring-cloud-contract-maven-plugin`, `OrderContractBase`, `@AutoConfigureStubRunner`.

---

## REST API Reference

### Products — `/api/products`
| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/api/products` | Basic | List all |
| `GET` | `/api/products/{id}` | Basic | Get by ID |
| `POST` | `/api/products` | Basic | Create product |
| `PUT` | `/api/products/{id}` | Basic | Update |
| `DELETE` | `/api/products/{id}` | Basic | Delete |

### Orders — `/api/orders`
| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/orders` | Basic | Place order |
| `GET` | `/api/orders/{id}` | Basic | Get order by ID |
| `PATCH` | `/api/orders/{id}/cancel` | Basic | Cancel |

### Users — `/api/users`
| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/users` | Basic | Create user |
| `GET` | `/api/users/{id}` | Basic | Get by ID |

> Default credentials: `user` / `password` (set in `application-test.yml`)

---

## Running the Application

### Prerequisites
- Java 21+, Maven 3.6+

```bash
cd 02-spring-testing-masterclass
mvn spring-boot:run
```

---

## Running the Tests

```bash
# Run all tests
mvn test

# Run a specific test class
mvn test -Dtest=OrderServiceTest
mvn test -Dtest=ProductControllerWebMvcTest
mvn test -Dtest=OrderIntegrationTest
mvn test -Dtest=WeatherClientWireMockTest

# Run with verbose output
mvn test -Dtest=NotificationServiceAwaitilityTest -pl . --no-transfer-progress
```

**Context startup cost per test type:**

| Test type | Context started? | Approx time |
|---|---|---|
| Mockito unit test | ❌ No | < 50ms |
| `@DataJpaTest` | ✅ JPA slice | ~1s |
| `@WebMvcTest` | ✅ Web slice | ~1.5s |
| `@SpringBootTest(NONE)` | ✅ Full | ~3s |
| `@SpringBootTest(RANDOM_PORT)` | ✅ Full + Tomcat | ~3s |

---

## Key Learning Points

| Concept | File to read |
|---|---|
| Mockito multi-dependency mock setup | `service/OrderServiceTest.java` |
| `@Nested` grouping + `@DisplayName` | `service/OrderServiceTest.java` |
| `@WebMvcTest` — web layer only | `controller/ProductControllerWebMvcTest.java` |
| `@WithMockUser` security in tests | `controller/ProductControllerWebMvcTest.java` |
| `@DataJpaTest` — repository only | `repository/ProductRepositoryDataJpaTest.java` |
| RestAssured fluent API | `integration/OrderIntegrationTest.java` |
| WireMock `@EnableWireMock` setup | `client/WeatherClientWireMockTest.java` |
| Simulating HTTP errors with WireMock | `WeatherClientWireMockTest` — `serverError()`, `serviceUnavailable()` |
| Awaitility `await().untilAsserted()` | `service/NotificationServiceAwaitilityTest.java` |
| CDC contract producer base class | `contract/OrderContractBase.java` |
| CDC Groovy contract DSL | `src/test/resources/contracts/order/*.groovy` |
| CDC consumer stub runner | `contract/OrderContractConsumerTest.java` |
