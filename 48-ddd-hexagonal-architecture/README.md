# 48 — DDD + Hexagonal Architecture

## What Is This Project?

A definitive reference for **Domain-Driven Design (DDD) and Hexagonal Architecture (Ports and Adapters)** — the architectural patterns that senior engineers are expected to know and apply. Demonstrates how to structure a Spring Boot application so domain logic is completely independent of frameworks, databases, and delivery mechanisms.

**Port:** `8120` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. The Core Problem DDD Solves

Traditional layered architecture (`Controller → Service → Repository → Entity`) leads to:
- **Anemic domain model** — entities are dumb data bags; all logic is in services
- **Fat services** — services grow to 2,000+ lines, impossible to test in isolation
- **Framework coupling** — business logic knows about JPA, HTTP, message queues
- **No business language** — code doesn't reflect how the business thinks

DDD and Hexagonal Architecture fix all of these.

---

### 2. Hexagonal Architecture — Ports and Adapters

```
                    ┌─────────────────────────────────┐
  HTTP Request ───▶ │  PRIMARY ADAPTERS (Driving)      │
  Kafka Message──▶  │  (Controller, Consumer, CLI)     │
  CLI Args ──────▶  │                                  │
                    │         ┌───────────┐            │
                    │         │  DOMAIN   │            │
                    │         │  (Ports)  │            │
                    │         └───────────┘            │
                    │                                  │
                    │  SECONDARY ADAPTERS (Driven)     │
                    │  (JPA Repo, Email, Kafka Producer)│ ◀─── Database
                    └─────────────────────────────────┘       ◀─── SMTP
                                                               ◀─── Kafka
```

**The Rule:** Arrows always point INWARD — the domain knows nothing about the outside world.

---

### 3. Package Structure (Enforces Boundaries)

```
src/main/java/com/ddd/
├── domain/                          # Pure Java — ZERO Spring imports
│   ├── model/
│   │   ├── Order.java               # Aggregate Root
│   │   ├── OrderLine.java           # Entity within aggregate
│   │   ├── OrderId.java             # Value Object (record)
│   │   ├── Money.java               # Value Object (record)
│   │   └── OrderStatus.java         # Enum
│   ├── event/
│   │   ├── OrderPlacedEvent.java    # Domain Event (record)
│   │   └── OrderCancelledEvent.java
│   ├── port/
│   │   ├── in/                      # USE CASES (incoming ports — interfaces)
│   │   │   ├── PlaceOrderUseCase.java
│   │   │   └── CancelOrderUseCase.java
│   │   └── out/                     # DRIVEN PORTS (outgoing ports — interfaces)
│   │       ├── OrderRepository.java  # NOT JpaRepository — plain interface
│   │       ├── PaymentGateway.java
│   │       └── NotificationService.java
│   └── service/                     # DOMAIN SERVICES (stateless domain logic)
│       └── OrderDomainService.java  # e.g., pricing rules, discount calculation
│
├── application/                     # Orchestration — uses domain, implements use cases
│   └── service/
│       ├── PlaceOrderService.java   # implements PlaceOrderUseCase
│       └── CancelOrderService.java  # implements CancelOrderUseCase
│
└── infrastructure/                  # Spring, JPA, Kafka, HTTP — implements ports
    ├── adapter/
    │   ├── in/
    │   │   ├── web/
    │   │   │   └── OrderController.java     # HTTP adapter (calls use cases)
    │   │   └── messaging/
    │   │       └── OrderEventConsumer.java  # Kafka adapter
    │   └── out/
    │       ├── persistence/
    │       │   ├── OrderJpaRepository.java  # Spring Data JPA interface
    │       │   ├── OrderEntity.java         # JPA @Entity (NOT domain model)
    │       │   └── OrderPersistenceAdapter.java  # implements domain OrderRepository
    │       ├── payment/
    │       │   └── StripePaymentAdapter.java  # implements PaymentGateway
    │       └── notification/
    │           └── EmailNotificationAdapter.java  # implements NotificationService
    └── config/
        └── BeanConfiguration.java   # Wire everything together
```

---

### 4. Aggregate Root

An **Aggregate** is a cluster of domain objects treated as a single unit for data changes.
The **Aggregate Root** is the only entry point — no code should hold a reference to inner entities directly.

```java
// domain/model/Order.java — Aggregate Root
public class Order {
    private final OrderId id;
    private CustomerId customerId;
    private List<OrderLine> lines = new ArrayList<>();  // inner entities
    private Money total;
    private OrderStatus status;
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    // Factory method — enforces invariants at creation
    public static Order create(CustomerId customerId, List<OrderLineRequest> requests) {
        if (requests.isEmpty()) throw new IllegalArgumentException("Order must have at least one item");
        Order order = new Order(OrderId.generate(), customerId);
        requests.forEach(r -> order.addLine(r.productId(), r.quantity(), r.unitPrice()));
        order.domainEvents.add(new OrderPlacedEvent(order.id, order.customerId));
        return order;
    }

    // Business method — not a setter!
    public void cancel(String reason) {
        if (status == OrderStatus.SHIPPED) throw new IllegalStateException("Cannot cancel shipped order");
        this.status = OrderStatus.CANCELLED;
        domainEvents.add(new OrderCancelledEvent(this.id, reason));
    }

    // Always access lines through root — never OrderLine directly
    public Money calculateTotal() { ... }

    // Collect and clear events (outbox pattern or direct publish)
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> events = new ArrayList<>(domainEvents);
        domainEvents.clear();
        return events;
    }
}
```

**Aggregate rules:**
- Save/load whole aggregate in one transaction
- Reference other aggregates by ID only — never by direct object reference
- Only the root enforces invariants

---

### 5. Value Object

Immutable; equality by value, not identity. Use Java `record` in Java 16+.

```java
// domain/model/Money.java — Value Object
public record Money(BigDecimal amount, Currency currency) {

    // Compact constructor — validation
    public Money {
        Objects.requireNonNull(amount, "amount required");
        Objects.requireNonNull(currency, "currency required");
        if (amount.compareTo(BigDecimal.ZERO) < 0)
            throw new IllegalArgumentException("Money cannot be negative");
        amount = amount.setScale(2, RoundingMode.HALF_UP);  // normalize
    }

    public Money add(Money other) {
        if (!this.currency.equals(other.currency)) throw new CurrencyMismatchException();
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public static Money of(BigDecimal amount, String currencyCode) {
        return new Money(amount, Currency.getInstance(currencyCode));
    }
}
```

---

### 6. Domain Event

Something that happened in the domain — past tense, immutable.

```java
// domain/event/OrderPlacedEvent.java
public record OrderPlacedEvent(
    OrderId orderId,
    CustomerId customerId,
    Money total,
    Instant occurredAt
) implements DomainEvent {
    public OrderPlacedEvent(OrderId orderId, CustomerId customerId, Money total) {
        this(orderId, customerId, total, Instant.now());
    }
}
```

Publishing options:
1. **Application service publishes** — after saving aggregate, pull events and publish
2. **Spring `ApplicationEventPublisher`** — in-process, `@Transactional` event listeners
3. **Outbox pattern** — save events to DB in same transaction, async relay to Kafka

---

### 7. Use Cases — Incoming Ports

```java
// domain/port/in/PlaceOrderUseCase.java
public interface PlaceOrderUseCase {
    OrderId placeOrder(PlaceOrderCommand command);

    record PlaceOrderCommand(CustomerId customerId, List<OrderLineRequest> lines) {}
}

// application/service/PlaceOrderService.java — Application Service
@UseCase  // custom stereotype annotation
@Transactional
public class PlaceOrderService implements PlaceOrderUseCase {

    private final OrderRepository orderRepository;   // outgoing port (injected)
    private final PaymentGateway paymentGateway;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public OrderId placeOrder(PlaceOrderCommand command) {
        Order order = Order.create(command.customerId(), command.lines());
        paymentGateway.authorise(order.calculateTotal());  // outgoing port
        orderRepository.save(order);                       // outgoing port
        order.pullDomainEvents().forEach(eventPublisher::publishEvent);
        return order.getId();
    }
}
```

---

### 8. Persistence Adapter (Outgoing Port Implementation)

```java
// infrastructure/adapter/out/persistence/OrderPersistenceAdapter.java
@PersistenceAdapter  // custom stereotype → @Component
class OrderPersistenceAdapter implements OrderRepository {  // domain interface

    private final OrderJpaRepository jpaRepository;   // Spring Data JPA
    private final OrderMapper mapper;                 // entity ↔ domain mapper

    @Override
    public void save(Order order) {
        OrderEntity entity = mapper.toEntity(order);
        jpaRepository.save(entity);
    }

    @Override
    public Optional<Order> findById(OrderId orderId) {
        return jpaRepository.findById(orderId.value())
                .map(mapper::toDomain);
    }
}
```

Key point: `OrderEntity` and `Order` are **different classes**. The domain model has no JPA annotations.

---

### 9. Bounded Context

A **Bounded Context** is a logical boundary inside which a particular domain model applies and has a clear, consistent meaning.

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│  Order Context   │────▶│ Payment Context  │────▶│ Notification    │
│                  │     │                  │     │ Context         │
│  Order           │     │  Payment         │     │  Notification   │
│  OrderLine       │     │  Invoice         │     │  Template       │
│  Customer (ref)  │     │  ChargeStatus    │     │  Channel        │
└─────────────────┘     └─────────────────┘     └─────────────────┘
   "Order" means           "Order" might mean       Doesn't know about
   customer + items        "a charge request"       orders at all
```

Each context has its own `Order` concept. Integration happens through domain events or APIs, not shared entities.

---

### 10. Anti-Corruption Layer (ACL)

When integrating with a legacy system or external API that has a different model:

```java
// infrastructure/adapter/out/legacy/LegacyInventoryAdapter.java
class LegacyInventoryAdapter implements InventoryPort {

    private final LegacyInventoryClient legacyClient;  // ugly legacy API
    private final LegacyInventoryMapper mapper;

    @Override
    public StockLevel checkStock(ProductId productId) {
        // Translate OUR domain concept to legacy API concept
        LegacyProductCode legacyCode = mapper.toLegacyCode(productId);
        LegacyStockResponse response = legacyClient.queryInventory(legacyCode);
        // Translate legacy response back to OUR domain concept
        return mapper.toStockLevel(response);
    }
}
```

The domain never sees the ugly legacy model — ACL handles translation.

---

### 11. Strangler Fig Pattern — Incremental Migration

Incrementally replace a monolith:
1. Put a **facade** (proxy) in front of the monolith
2. Route new features to new microservices
3. Gradually migrate old features to new services
4. When monolith handles zero traffic → remove it

```java
@RestController
class ProductController {
    @GetMapping("/products/{id}")
    ProductDto get(@PathVariable Long id) {
        if (newServiceAvailable(id)) {
            return newProductService.findById(id);   // new hexagonal service
        }
        return legacyProductService.findById(id);    // old monolith call
    }
}
```

---

### 12. Flyway Schema for DDD

In DDD, the persistence schema follows the **aggregate boundary**, not the domain model exactly:

```sql
-- V1__create_order_schema.sql
CREATE TABLE orders (
    id          UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    status      VARCHAR(50) NOT NULL,
    total_amount DECIMAL(19,2) NOT NULL,
    total_currency VARCHAR(3) NOT NULL,
    created_at  TIMESTAMP NOT NULL
);

CREATE TABLE order_lines (
    id         UUID PRIMARY KEY,
    order_id   UUID NOT NULL REFERENCES orders(id),
    product_id UUID NOT NULL,
    quantity   INT NOT NULL,
    unit_price_amount   DECIMAL(19,2) NOT NULL,
    unit_price_currency VARCHAR(3) NOT NULL
);
```

---

## Running the Project

```bash
cd 48-ddd-hexagonal-architecture
mvn spring-boot:run
# App:        http://localhost:8120
# Actuator:   http://localhost:8120/actuator/health
# H2 console: http://localhost:8120/h2-console
```
