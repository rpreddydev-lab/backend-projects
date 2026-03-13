# 29 — Spring CQRS Masterclass

## What & Why

| Question | Answer |
|----------|--------|
| **What is this project?** | A hands-on implementation of Command Query Responsibility Segregation (CQRS) with Event Sourcing in Spring Boot — featuring a custom `CommandBus`, `QueryBus`, domain aggregate, event store, and read-model projections. |
| **Why does it matter?** | CQRS separates read and write models enabling independent scaling, optimised data shapes per use case, and a full audit trail via event sourcing. |
| **Core framework** | Spring Boot 3.2 + Spring Data JPA + H2 (no Axon framework — pure Spring) |
| **Port** | `8101` |
| **Database** | H2 in-memory (`cqrsdb`) — two schemas: write model (orders, order_items) + read model (order_views) + event store (stored_events) |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [CQRS Interfaces](#cqrs-interfaces)
4. [CommandBus & QueryBus](#commandbus--querybus)
5. [Commands & Command Handlers](#commands--command-handlers)
6. [Domain Aggregate: Order](#domain-aggregate-order)
7. [Event Store](#event-store)
8. [Projections — Building the Read Model](#projections--building-the-read-model)
9. [Queries & Query Handlers](#queries--query-handlers)
10. [Write vs Read Controllers](#write-vs-read-controllers)
11. [Event Flow End-to-End](#event-flow-end-to-end)
12. [API Reference](#api-reference)
13. [Running the Project](#running-the-project)
14. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌──────────────────────────────────────────────────────────────┐
│                      COMMAND SIDE (Write)                     │
│                                                               │
│  OrderCommandController  →  CommandBus  →  CommandHandler     │
│                                    │                          │
│                              PlaceOrder                       │
│                              ConfirmOrder                     │
│                              ShipOrder                        │
│                              CancelOrder                      │
│                              AddOrderItem                     │
│                                    │                          │
│                          ┌─────────▼──────────┐              │
│                          │  Order (Aggregate)  │              │
│                          │  Write Model (JPA)  │              │
│                          └─────────┬──────────┘              │
│                                    │  publishes DomainEvents  │
│                          ┌─────────▼──────────┐              │
│                          │    EventStore       │              │
│                          │  stored_events      │              │
│                          │  (append-only)      │              │
└──────────────────────────┼─────────────────────┘             │
                           │ Spring Events                       │
┌──────────────────────────▼─────────────────────┐             │
│                  OrderProjection                 │             │
│  @EventListener → updates OrderView (read model)│             │
└──────────────────────────┬─────────────────────┘             │
                           │                                     │
┌──────────────────────────▼─────────────────────────────────┐ │
│                     QUERY SIDE (Read)                        │ │
│                                                              │ │
│  OrderQueryController  →  QueryBus  →  QueryHandler          │ │
│                                    │                         │ │
│                        GetOrderById / GetByCustomer / GetByStatus │
│                                    │                         │ │
│                          ┌─────────▼──────────┐             │ │
│                          │    OrderView        │             │ │
│                          │  Read Model (JPA)   │             │ │
│                          │  (denormalized)     │             │ │
│                          └─────────────────────┘            │ │
└──────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
src/main/java/com/cqrs/
├── cqrs/                           # CQRS framework interfaces
│   ├── Command.java
│   ├── CommandBus.java
│   ├── CommandHandler.java
│   ├── Query.java
│   ├── QueryBus.java
│   ├── QueryHandler.java
│   └── DomainEvent.java
├── infrastructure/                 # Framework implementations
│   ├── SimpleCommandBus.java
│   ├── SimpleQueryBus.java
│   └── eventstore/
│       ├── EventStore.java         # Append-only event log
│       ├── StoredEvent.java
│       └── StoredEventRepository.java
├── domain/
│   ├── model/
│   │   ├── Order.java              # Aggregate root (write model)
│   │   ├── OrderItem.java
│   │   └── OrderStatus.java
│   ├── event/                      # Domain events
│   │   ├── OrderPlacedEvent.java
│   │   ├── OrderConfirmedEvent.java
│   │   ├── OrderShippedEvent.java
│   │   ├── OrderCancelledEvent.java
│   │   └── OrderItemAddedEvent.java
│   └── repository/
│       └── OrderRepository.java    # Write model repository
├── application/
│   ├── command/                    # Command DTOs
│   │   ├── PlaceOrderCommand.java
│   │   ├── ConfirmOrderCommand.java
│   │   ├── ShipOrderCommand.java
│   │   ├── CancelOrderCommand.java
│   │   └── AddOrderItemCommand.java
│   ├── handler/                    # Command handlers
│   │   ├── PlaceOrderCommandHandler.java
│   │   └── ...
│   ├── query/                      # Query DTOs
│   │   ├── GetOrderByIdQuery.java
│   │   └── ...
│   ├── queryhandler/               # Query handlers
│   │   └── GetOrderByIdQueryHandler.java
│   └── projection/
│       └── OrderProjection.java    # Maintains read model
├── readmodel/
│   ├── OrderView.java              # Denormalized read model entity
│   └── OrderViewRepository.java
└── api/
    ├── OrderCommandController.java # Write-side HTTP controller
    └── OrderQueryController.java   # Read-side HTTP controller
```

---

## CQRS Interfaces

The project defines a minimal CQRS framework from scratch — no external library required.

```java
// Marker interface for commands
public interface Command {}

// Marker interface for queries
public interface Query<R> {}

// Marker interface for domain events
public interface DomainEvent {
    String getAggregateId();
    String getEventType();
    LocalDateTime getOccurredAt();
}

// Command handler: one handler per command type
public interface CommandHandler<C extends Command> {
    void handle(C command);
    Class<C> getCommandType();   // used by CommandBus for registration
}

// Query handler: one handler per query type, returns a result
public interface QueryHandler<Q extends Query<R>, R> {
    R handle(Q query);
    Class<Q> getQueryType();
}
```

---

## CommandBus & QueryBus

### SimpleCommandBus — Auto-discovery of Handlers

```java
@Component
public class SimpleCommandBus implements CommandBus {

    private final Map<Class<?>, CommandHandler<Command>> registry = new HashMap<>();

    // Spring injects ALL CommandHandler beans as a list
    @SuppressWarnings({"unchecked", "rawtypes"})
    public SimpleCommandBus(List<CommandHandler> handlers) {
        for (CommandHandler handler : handlers) {
            Class<?> commandType = handler.getCommandType();
            registry.put(commandType, handler);
            log.info("Registered {} for {}", handler.getClass().getSimpleName(),
                commandType.getSimpleName());
        }
    }

    @Override
    public void dispatch(Command command) {
        CommandHandler<Command> handler = registry.get(command.getClass());
        if (handler == null)
            throw new IllegalStateException("No handler for: " + command.getClass().getSimpleName());
        handler.handle(command);
    }
}
```

> Spring automatically injects `List<CommandHandler>` — all beans implementing the interface. The bus builds a `HashMap<CommandType, Handler>` at startup. Dispatching is **O(1)** — just a map lookup.

### SimpleQueryBus

```java
@Component
public class SimpleQueryBus implements QueryBus {

    private final Map<Class<?>, QueryHandler<Query<Object>, Object>> registry = new HashMap<>();

    @SuppressWarnings({"unchecked", "rawtypes"})
    public SimpleQueryBus(List<QueryHandler> handlers) {
        for (QueryHandler handler : handlers) {
            registry.put(handler.getQueryType(), handler);
        }
    }

    @Override
    public <R> R dispatch(Query<R> query) {
        QueryHandler<Query<R>, R> handler = (QueryHandler<Query<R>, R>) registry.get(query.getClass());
        if (handler == null)
            throw new IllegalStateException("No handler for: " + query.getClass().getSimpleName());
        return handler.handle(query);
    }
}
```

---

## Commands & Command Handlers

### PlaceOrderCommand

```java
public class PlaceOrderCommand implements Command {
    private final String orderId;
    private final String customerId;
    private final String customerEmail;
    private final List<OrderItem> items;
    // constructor + getters
}
```

### PlaceOrderCommandHandler

```java
@Component
@Transactional
public class PlaceOrderCommandHandler implements CommandHandler<PlaceOrderCommand> {

    @Override
    public void handle(PlaceOrderCommand command) {
        // 1. Idempotency check
        if (orderRepository.existsById(command.getOrderId()))
            throw new IllegalArgumentException("Order already exists: " + command.getOrderId());

        // 2. Create aggregate via factory method
        Order order = Order.create(
            command.getOrderId(),
            command.getCustomerId(),
            command.getCustomerEmail(),
            command.getItems());

        // 3. Persist write model (normalised relational)
        orderRepository.save(order);

        // 4. Append event to event store
        OrderPlacedEvent event = new OrderPlacedEvent(
            order.getId(), order.getCustomerId(), order.getCustomerEmail(),
            order.getItems(), order.getTotalAmount());
        eventStore.append(event, "Order");

        // 5. Publish Spring event → projection will update read model
        eventPublisher.publishEvent(event);
    }

    @Override
    public Class<PlaceOrderCommand> getCommandType() { return PlaceOrderCommand.class; }
}
```

### All Commands

| Command | Aggregate Transition | Event Published |
|---------|---------------------|-----------------|
| `PlaceOrderCommand` | Create → PENDING | `OrderPlacedEvent` |
| `ConfirmOrderCommand` | PENDING → CONFIRMED | `OrderConfirmedEvent` |
| `ShipOrderCommand` | CONFIRMED → SHIPPED | `OrderShippedEvent` |
| `CancelOrderCommand` | PENDING/CONFIRMED → CANCELLED | `OrderCancelledEvent` |
| `AddOrderItemCommand` | PENDING only | `OrderItemAddedEvent` |

---

## Domain Aggregate: Order

The `Order` aggregate root encapsulates all business rules for state transitions.

```java
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private String id;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderItem> items;

    private BigDecimal totalAmount;

    /** Domain events collected during this session — NOT persisted */
    @Transient
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    // ── Factory method (creation is a business operation) ───────────────
    public static Order create(String id, String customerId, String email, List<OrderItem> items) {
        if (items == null || items.isEmpty())
            throw new IllegalArgumentException("Order must have at least one item");

        Order order = new Order();
        order.id = id;
        order.status = OrderStatus.PENDING;
        order.items = new ArrayList<>(items);
        order.totalAmount = items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return order;
    }

    // ── State transitions with invariant enforcement ──────────────────────
    public void confirm() {
        if (status != OrderStatus.PENDING)
            throw new IllegalStateException("Only PENDING orders can be confirmed, current: " + status);
        this.status = OrderStatus.CONFIRMED;
    }

    public void ship() {
        if (status != OrderStatus.CONFIRMED)
            throw new IllegalStateException("Only CONFIRMED orders can be shipped, current: " + status);
        this.status = OrderStatus.SHIPPED;
    }

    public void cancel() {
        if (status == OrderStatus.SHIPPED || status == OrderStatus.DELIVERED)
            throw new IllegalStateException("Cannot cancel: order is already " + status);
        this.status = OrderStatus.CANCELLED;
    }
}
```

### Order State Machine

```
         PlaceOrder
            │
            ▼
         PENDING ──── AddOrderItem (self-loop)
            │
         ConfirmOrder
            │
            ▼
        CONFIRMED
            │
          ShipOrder
            │
            ▼
          SHIPPED
            │
        (auto/deliver)
            │
            ▼
         DELIVERED

CancelOrder is valid from PENDING or CONFIRMED only.
```

---

## Event Store

```java
@Service
@Transactional
public class EventStore {

    /** Append an event. Sequence = count of existing events for this aggregate. */
    public StoredEvent append(DomainEvent event, String aggregateType) {
        long nextSequence = storedEventRepository.countByAggregateId(event.getAggregateId());
        String payload = objectMapper.writeValueAsString(event);

        StoredEvent stored = new StoredEvent(
            event.getAggregateId(), aggregateType,
            event.getEventType(), payload, nextSequence);

        return storedEventRepository.save(stored);
    }

    /** Load all events for an aggregate in sequence order (for replay). */
    public List<StoredEvent> loadEvents(String aggregateId) {
        return storedEventRepository.findByAggregateIdOrderBySequenceNumberAsc(aggregateId);
    }
}
```

### StoredEvent Entity

```
stored_events table:
┌────┬─────────────┬───────────────┬──────────────────┬─────────┬────────────┬────────────────┐
│ id │ aggregateId │ aggregateType │ eventType        │ seqNum  │ occurredAt │ payload (JSON) │
├────┼─────────────┼───────────────┼──────────────────┼─────────┼────────────┼────────────────┤
│  1 │ ORD-001     │ Order         │ OrderPlaced      │ 0       │ 2025-01-10 │ { "orderId":…} │
│  2 │ ORD-001     │ Order         │ OrderConfirmed   │ 1       │ 2025-01-11 │ { "orderId":…} │
│  3 │ ORD-001     │ Order         │ OrderShipped     │ 2       │ 2025-01-12 │ { "tracking":…}│
└────┴─────────────┴───────────────┴──────────────────┴─────────┴────────────┴────────────────┘
```

> **Projection rebuild:** If the read model is ever lost or schema changes, replay all events from `stored_events` in `sequenceNumber ASC` order to reconstruct `OrderView` exactly.

---

## Projections — Building the Read Model

The `OrderProjection` listens to domain events (via Spring's `@EventListener`) and maintains the `order_views` read model.

```java
@Component
@Transactional
public class OrderProjection {

    @EventListener
    public void on(OrderPlacedEvent event) {
        // Create a new read model entry
        OrderView view = new OrderView(
            event.getOrderId(),
            event.getCustomerId(),
            event.getCustomerEmail(),
            event.getTotalAmount(),
            event.getItems().size());
        orderViewRepository.save(view);
    }

    @EventListener
    public void on(OrderConfirmedEvent event) {
        // Update status in read model
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markConfirmed();
            orderViewRepository.save(view);
        });
    }

    @EventListener
    public void on(OrderShippedEvent event) {
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markShipped(event.getTrackingNumber());
            orderViewRepository.save(view);
        });
    }

    @EventListener
    public void on(OrderCancelledEvent event) {
        orderViewRepository.findById(event.getOrderId()).ifPresent(view -> {
            view.markCancelled();
            orderViewRepository.save(view);
        });
    }
}
```

### OrderView — Denormalized Read Model

```java
@Entity
@Table(name = "order_views")
public class OrderView {
    @Id
    private String orderId;
    private String customerId;
    private String customerEmail;
    private String status;
    private BigDecimal totalAmount;
    private int itemCount;
    private String trackingNumber;      // set when shipped
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

> The read model is **flat and denormalized** — no joins needed. A query for "all orders for customer X" becomes a simple `SELECT * FROM order_views WHERE customer_id = ?`.

---

## Queries & Query Handlers

```java
// Query object
public class GetOrderByIdQuery implements Query<OrderView> {
    private final String orderId;
    // constructor + getter
}

// Query handler
@Component
@Transactional(readOnly = true)
public class GetOrderByIdQueryHandler implements QueryHandler<GetOrderByIdQuery, OrderView> {

    @Override
    public OrderView handle(GetOrderByIdQuery query) {
        return orderViewRepository.findById(query.getOrderId())
            .orElseThrow(() -> new IllegalArgumentException("Order not found: " + query.getOrderId()));
    }

    @Override
    public Class<GetOrderByIdQuery> getQueryType() { return GetOrderByIdQuery.class; }
}
```

### All Queries

| Query | Returns | Description |
|-------|---------|-------------|
| `GetOrderByIdQuery` | `OrderView` | Single order by ID |
| `GetOrdersByCustomerQuery` | `List<OrderView>` | All orders for a customer |
| `GetOrdersByStatusQuery` | `List<OrderView>` | All orders with a given status |
| `GetOrderEventHistoryQuery` | `List<StoredEvent>` | Full event history for an order |

---

## Write vs Read Controllers

### OrderCommandController (Write Side)

```java
@RestController
@RequestMapping("/api/commands/orders")
public class OrderCommandController {

    @PostMapping
    public ResponseEntity<Void> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        PlaceOrderCommand command = new PlaceOrderCommand(
            "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            request.getCustomerId(), request.getCustomerEmail(), request.getItems());
        commandBus.dispatch(command);
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }

    @PostMapping("/{orderId}/confirm")
    public ResponseEntity<Void> confirmOrder(@PathVariable String orderId) {
        commandBus.dispatch(new ConfirmOrderCommand(orderId));
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/{orderId}/ship")
    public ResponseEntity<Void> shipOrder(@PathVariable String orderId,
                                           @Valid @RequestBody ShipOrderRequest req) {
        commandBus.dispatch(new ShipOrderCommand(orderId, req.getTrackingNumber()));
        return ResponseEntity.accepted().build();
    }
}
```

> **HTTP 202 Accepted** — commands return `202` not `200` because the result may not be immediately visible in the read model (conceptual async even when sync in this demo).

### OrderQueryController (Read Side)

```java
@RestController
@RequestMapping("/api/queries/orders")
public class OrderQueryController {

    @GetMapping("/{orderId}")
    public OrderView getOrder(@PathVariable String orderId) {
        return queryBus.dispatch(new GetOrderByIdQuery(orderId));
    }

    @GetMapping("/customer/{customerId}")
    public List<OrderView> getByCustomer(@PathVariable String customerId) {
        return queryBus.dispatch(new GetOrdersByCustomerQuery(customerId));
    }

    @GetMapping("/{orderId}/events")
    public List<StoredEvent> getEventHistory(@PathVariable String orderId) {
        return queryBus.dispatch(new GetOrderEventHistoryQuery(orderId));
    }
}
```

---

## Event Flow End-to-End

```
POST /api/commands/orders
         │
         ▼
 OrderCommandController
         │ creates PlaceOrderCommand
         ▼
 CommandBus.dispatch(command)
         │ O(1) registry lookup
         ▼
 PlaceOrderCommandHandler.handle()
         │
         ├─ orderRepository.save(order)     → INSERT orders, order_items
         │
         ├─ eventStore.append(event)        → INSERT stored_events
         │
         └─ eventPublisher.publishEvent()   → Spring Event dispatched
                    │
                    ▼
           OrderProjection.on(event)        → INSERT order_views
                    │
                    ▼
           [Handler returns]

GET /api/queries/orders/ORD-001
         │
         ▼
 QueryBus.dispatch(GetOrderByIdQuery)
         │
         ▼
 GetOrderByIdQueryHandler.handle()
         │
         ▼
 SELECT * FROM order_views WHERE order_id = ?  ← fast, no joins
```

---

## API Reference

### Command Endpoints (Write Side)

| Method | Path | Body | Description |
|--------|------|------|-------------|
| `POST` | `/api/commands/orders` | `PlaceOrderRequest` | Place new order |
| `POST` | `/api/commands/orders/{id}/confirm` | — | Confirm pending order |
| `POST` | `/api/commands/orders/{id}/ship` | `ShipOrderRequest` | Ship confirmed order |
| `POST` | `/api/commands/orders/{id}/cancel` | `{ "reason": "..." }` | Cancel order |
| `POST` | `/api/commands/orders/{id}/items` | `AddOrderItemRequest` | Add item to pending order |

### Query Endpoints (Read Side)

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/queries/orders/{id}` | Get order by ID |
| `GET` | `/api/queries/orders/customer/{customerId}` | Orders by customer |
| `GET` | `/api/queries/orders/status/{status}` | Orders by status |
| `GET` | `/api/queries/orders/{id}/events` | Full event history |

### cURL Examples

```bash
# Place an order
curl -X POST http://localhost:8101/api/commands/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "customerEmail": "customer@example.com",
    "items": [{"productName": "Laptop", "quantity": 1, "unitPrice": 1299.99}]
  }'

# Confirm it
curl -X POST http://localhost:8101/api/commands/orders/ORD-XXXXXXXX/confirm

# Query the read model
curl http://localhost:8101/api/queries/orders/ORD-XXXXXXXX

# View event history
curl http://localhost:8101/api/queries/orders/ORD-XXXXXXXX/events
```

**H2 Console:** `http://localhost:8101/h2-console` (JDBC URL: `jdbc:h2:mem:cqrsdb`)

---

## Running the Project

```bash
cd /Users/raygapu/purushotham/projects/29-spring-cqrs-masterclass
./mvnw spring-boot:run
```

Application starts on port **8101**.

---

## Key Learning Points

| Concept | Key Insight |
|---------|-------------|
| **CQRS** | Separate command (write) and query (read) models — each optimised for its use case |
| **CommandBus** | Decouples controller from handler — allows adding middleware (logging, retry, auth) transparently |
| **O(1) dispatch** | `Map<Class, Handler>` built at startup; dispatching is a single map lookup |
| **Spring list injection** | `List<CommandHandler>` in constructor — Spring injects ALL matching beans. Enables auto-discovery of handlers |
| **Aggregate root** | Encapsulates all business rules. Only public factory methods and transition methods are exposed |
| **`@Transient` domain events** | Collect events during the request but don't persist them with JPA. Publish after successful save |
| **EventStore** | Append-only log — provides full audit history and enables read model rebuild by event replay |
| **Projection** | Listens to domain events, maintains denormalised `OrderView` table for fast queries |
| **Projection rebuild** | Drop read model, replay all stored events in sequence to reconstruct — essential for schema migrations |
| **`@ElementCollection`** | Maps `List<OrderItem>` to a separate `order_items` table without a full `@OneToMany` entity |
| **HTTP 202 Accepted** | Commands return 202 (conceptually async) — the read model may lag behind the write model |
| **Write vs Read separation** | Two controllers, two URL namespaces (`/commands/*` and `/queries/*`) — clear architectural boundary |
