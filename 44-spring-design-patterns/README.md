# 44 — Spring Design Patterns

## What Is This Project?

A comprehensive reference for **all 23 GOF design patterns plus enterprise patterns**, implemented with Spring Boot. Each pattern is demonstrated with a real-world Spring use case and explained in the context of how Spring itself uses it internally.

**Port:** `8116` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### SOLID Principles
- **S** — Single Responsibility: one class, one reason to change. `OrderService` only handles orders; `EmailService` only sends email.
- **O** — Open/Closed: `ReportGenerator` interface + pluggable implementations; adding PDF doesn't change existing CSV code.
- **L** — Liskov Substitution: `Bird` → `FlyingBird` → `Sparrow`; a `Penguin` should NOT extend `FlyingBird`.
- **I** — Interface Segregation: `Readable`, `Writable`, `Deletable` instead of one fat `Repository`.
- **D** — Dependency Inversion: `OrderService` depends on `PaymentGateway` interface, not `StripePaymentGateway`.

---

### Creational Patterns

| Pattern | Spring Example | Key Point |
|---------|---------------|-----------|
| **Singleton** | Every `@Bean` with default scope | JVM-level: `enum`; Spring-level: container singleton |
| **Factory Method** | `BeanFactory.getBean()` | Subclass decides which class to instantiate |
| **Abstract Factory** | `DataSource` auto-configuration | Family of related objects without specifying concrete classes |
| **Builder** | `UriComponentsBuilder`, `SecurityFilterChain` DSL | Step-by-step construction of complex objects |
| **Prototype** | `@Scope("prototype")` | New instance per request; `ObjectProvider<T>` for lazy retrieval |

### Structural Patterns

| Pattern | Spring Example | Key Point |
|---------|---------------|-----------|
| **Adapter** | `HandlerAdapter`, `JpaVendorAdapter` | Convert one interface to another |
| **Bridge** | `Logging` abstraction over SLF4J / Log4j / Logback | Decouple abstraction from implementation |
| **Composite** | `CompositeItemProcessor` (Spring Batch), `FilterChainProxy` | Tree structure; treat individual and groups uniformly |
| **Decorator** | `BufferedInputStream`, `@Transactional` proxy wrapping beans | Add behaviour without subclassing |
| **Facade** | `JdbcTemplate`, `RedisTemplate` | Simple interface over complex subsystem |
| **Flyweight** | `String` pool, cached `Integer` values | Share common state to reduce memory |
| **Proxy** | `@Transactional`, `@Cacheable`, `@Async` — all AOP proxies | Control access; JDK dynamic proxy vs CGLIB |

### Behavioral Patterns

| Pattern | Spring Example | Key Point |
|---------|---------------|-----------|
| **Chain of Responsibility** | `SecurityFilterChain`, `HandlerInterceptor` chain | Pass request along chain until handled |
| **Command** | `CommandBus` (project 29 CQRS), `Runnable` | Encapsulate a request as an object |
| **Interpreter** | SpEL (`#root.args[0]`), `@Query` JPQL | Grammar for a language |
| **Iterator** | `Iterable<T>`, Java `Iterator`, Spring Batch `ItemReader` | Sequential access without exposing internal structure |
| **Mediator** | `ApplicationEventPublisher` | Objects communicate through a mediator |
| **Memento** | Hibernate Envers snapshots, undo history | Capture and restore object state |
| **Observer** | `@EventListener`, `ApplicationListener` | One-to-many dependency; notify all dependents |
| **State** | Order state machine (PENDING → CONFIRMED → SHIPPED) | Behaviour changes based on internal state |
| **Strategy** | `PaymentGatewayProvider`, `ReportGenerator`, `SmsProvider` | Family of algorithms, swap at runtime |
| **Template Method** | `JdbcTemplate`, `RestTemplate`, `AbstractBeanFactory` | Define algorithm skeleton, subclasses fill in steps |
| **Visitor** | `BeanDefinitionVisitor`, expression tree visitor | New operation without changing classes |

### Enterprise Patterns
- **Repository** — `JpaRepository<T, ID>`; abstraction over persistence
- **Unit of Work** — Hibernate `Session` / JPA `EntityManager`; tracks changes, flushes in one transaction
- **Service Layer** — `@Service` classes; defines application's boundary
- **DTO (Data Transfer Object)** — `record` classes for request/response; decouple API from entity
- **Value Object** — `@Embeddable` (`Address`, `Money`); equality by value, immutable
- **Identity Map** — Hibernate first-level cache; same entity not loaded twice per session
- **Lazy Load** — JPA `FetchType.LAZY`; proxy placeholder until accessed
- **Data Mapper** — MapStruct; maps between entity and DTO without coupling

---

## Running the Project

```bash
cd 44-spring-design-patterns
mvn spring-boot:run
# H2 console: http://localhost:8116/h2-console
```
