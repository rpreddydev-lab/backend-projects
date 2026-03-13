# 13 — Spring Streaming Masterclass

## What Is This Project?

A **comprehensive Spring WebFlux streaming reference** demonstrating all major reactive and
real-time communication technologies available in the Spring ecosystem:

- **Server-Sent Events (SSE)** — browser-native one-way push over HTTP
- **Reactive WebSocket** — full-duplex bidirectional messaging
- **RSocket** — all four interaction models (request-response, request-stream, fire-and-forget, channel)
- **WebFlux (Reactive REST)** — non-blocking HTTP with `Flux`/`Mono`
- **R2DBC** — reactive relational database access (no blocking JDBC)
- **Reactor Sinks** — in-memory multicast hot publisher for fan-out

The application models a real-time trading platform with products, stock prices, notifications,
and a multi-room chat — practical domain objects that justify each streaming technology.

---

## Why Does It Exist?

| Common Problem | Solution Shown Here |
|---|---|
| "I need to push live updates to the browser without polling" | SSE with `Flux<ServerSentEvent<T>>` — browser reconnects automatically |
| "I need full-duplex chat / gaming / collaboration" | Reactive WebSocket with `WebSocketHandler` + Reactor Sinks broadcast |
| "I want to stream a DB query result without loading it all into memory" | `Flux<Product>` from R2DBC + `APPLICATION_NDJSON_VALUE` content type |
| "How do I broadcast one event to many connected clients?" | `Sinks.Many.multicast().replay()` — one publisher, many subscribers |
| "I need efficient binary streaming between services" | RSocket over TCP — framing, multiplexing, backpressure built-in |
| "My blocking JDBC causes thread starvation in WebFlux" | R2DBC reactive driver — all DB operations return `Mono`/`Flux` |
| "I want SSE with reconnect logic" | `ServerSentEvent.builder().retry(Duration.ofSeconds(3))` — browser auto-reconnects |

---

## How Is It Implemented?

```
Browser / Client
      │
      │── SSE (HTTP GET, text/event-stream) ──────────► SseController
      │   Flux<ServerSentEvent<T>> never completes
      │
      │── WebSocket (ws://) ──────────────────────────► WebSocketConfig
      │   /ws/chat   → ChatWebSocketHandler (Sinks broadcast)
      │   /ws/stocks → StockTickerWebSocketHandler
      │   /ws/echo   → EchoWebSocketHandler
      │
      │── REST (HTTP, Mono/Flux) ─────────────────────► ProductController
      │   /api/products/stream → NDJSON stream
      │
      │── RSocket (TCP port 7000) ────────────────────► StockRSocketController
          request-response:   stocks.price.{symbol}
          request-stream:     stocks.stream.{symbol}
          fire-and-forget:    notifications.send
          request-channel:    stocks.channel.{symbols}

Services (hot publishers):
  StockPriceService   → Flux.interval() + random price changes → Sinks
  MetricsStreamService→ Flux.interval() → simulated metrics
  NotificationService → Sinks.Many.multicast() per user
  ChatService         → Sinks.Many.replay(50) per room

Data layer:
  R2DBC (reactive H2) → ProductRepository (ReactiveCrudRepository)
  @EnableR2dbcAuditing → @CreatedDate / @LastModifiedDate
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [Server-Sent Events (SSE)](#1-server-sent-events-sse)
   - [ServerSentEvent Wrapper](#2-serversentevent-wrapper)
   - [Reactive WebSocket](#3-reactive-websocket)
   - [Reactor Sinks — Hot Publisher Broadcast](#4-reactor-sinks--hot-publisher-broadcast)
   - [RSocket — Request-Response](#5-rsocket--request-response)
   - [RSocket — Request-Stream](#6-rsocket--request-stream)
   - [RSocket — Fire-and-Forget](#7-rsocket--fire-and-forget)
   - [RSocket — Request-Channel](#8-rsocket--request-channel)
   - [Reactive REST with WebFlux](#9-reactive-rest-with-webflux)
   - [R2DBC — Reactive Database](#10-r2dbc--reactive-database)
   - [Flux vs Mono Cheat Sheet](#11-flux-vs-mono-cheat-sheet)
4. [REST API Reference](#rest-api-reference)
5. [WebSocket Endpoints](#websocket-endpoints)
6. [RSocket Routes](#rsocket-routes)
7. [Running the Application](#running-the-application)
8. [Running the Tests](#running-the-tests)
9. [Configuration Reference](#configuration-reference)
10. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| Spring Boot WebFlux | 3.2.3 | Reactive HTTP, SSE, WebSocket |
| Spring Boot RSocket | 3.2.3 | RSocket server (TCP port 7000) |
| Spring Data R2DBC | 3.2.3 | Reactive relational DB access |
| r2dbc-h2 | 3.2.3 | Reactive H2 driver for development |
| reactor-extra | 3.x | Extra Reactor operators (windowing, etc.) |
| reactor-test | 3.x | `StepVerifier` for testing reactive streams |
| Spring Security | 3.2.3 | Reactive security (CSRF disabled for SSE/WS) |
| H2 Database | 2.x | In-memory database via R2DBC |
| Java | 21 | Virtual threads compatible |

---

## Project Structure

```
13-spring-streaming-masterclass/
└── src/
    ├── main/java/com/streaming/masterclass/
    │   ├── StreamingMasterApplication.java        # Entry point
    │   ├── config/
    │   │   ├── WebSocketConfig.java               # URL → handler mapping; WebSocketHandlerAdapter
    │   │   ├── R2dbcConfig.java                   # @EnableR2dbcAuditing; schema.sql initializer
    │   │   └── SecurityConfig.java                # Disable CSRF for SSE/WS; permit /sse/**, /ws/**
    │   ├── controller/
    │   │   ├── SseController.java                 # SSE endpoints: heartbeat, stocks, metrics, notifications
    │   │   └── ProductController.java             # Reactive REST CRUD + streaming NDJSON endpoint
    │   ├── websocket/
    │   │   ├── ChatWebSocketHandler.java          # Multi-room chat with Sinks broadcast
    │   │   ├── StockTickerWebSocketHandler.java   # Server pushes stock prices, client reads only
    │   │   └── EchoWebSocketHandler.java          # Simple echo: receive → uppercase → send back
    │   ├── rsocket/
    │   │   └── StockRSocketController.java        # All 4 RSocket patterns: @MessageMapping routes
    │   ├── service/
    │   │   ├── ChatService.java                   # Sinks.Many.replay(50) per room
    │   │   ├── NotificationService.java           # Sinks.Many.multicast() per user
    │   │   ├── StockPriceService.java             # Flux.interval() + random walk price simulation
    │   │   ├── MetricsStreamService.java          # Simulated CPU/memory/request metrics stream
    │   │   └── ProductService.java                # R2DBC CRUD with reactive operators
    │   ├── repository/
    │   │   └── ProductRepository.java             # ReactiveCrudRepository<Product, Long>
    │   ├── domain/
    │   │   ├── Product.java                       # @Table R2DBC entity with @CreatedDate
    │   │   ├── StockPrice.java                    # symbol, price, change%, timestamp
    │   │   ├── ChatMessage.java                   # type (CHAT/JOIN/LEAVE), roomId, sender, text
    │   │   ├── Notification.java                  # id, targetUserId, title, body, type
    │   │   ├── MetricDataPoint.java               # metricName, value, unit, timestamp
    │   │   └── OrderEvent.java                    # orderId, status, timestamp
    │   └── resources/
    │       ├── application.yml                    # HTTP port 8080, RSocket port 7000, R2DBC H2
    │       ├── schema.sql                         # CREATE TABLE products
    │       └── data.sql                           # INSERT sample products
    └── test/
        ├── controller/
        │   ├── ProductControllerTest.java         # @WebFluxTest + WebTestClient
        │   └── SseControllerTest.java             # WebTestClient.get().exchange() SSE assertions
        ├── rsocket/
        │   └── StockRSocketControllerTest.java    # @SpringBootTest + RSocketRequester
        └── service/
            ├── ChatServiceTest.java               # StepVerifier.create().expectNext()
            ├── NotificationServiceTest.java
            ├── ProductServiceTest.java
            └── StockPriceServiceTest.java
```

---

## Core Concepts

### 1. Server-Sent Events (SSE)

SSE is a **one-way push** from server to browser over a regular HTTP connection.
The browser reconnects automatically if the connection drops.

**How it works:**
```
Browser:  GET /sse/stocks HTTP/1.1
          Accept: text/event-stream

Server:   HTTP/1.1 200 OK
          Content-Type: text/event-stream
          Transfer-Encoding: chunked

          id: 1
          event: stock-price
          retry: 3000
          data: {"symbol":"AAPL","price":185.32}

          id: 2
          event: stock-price
          data: {"symbol":"GOOG","price":141.07}

          (keeps going until client disconnects)
```

**Spring WebFlux implementation:**
```java
@GetMapping(value = "/stocks", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<ServerSentEvent<StockPrice>> stockPrices() {
    return stockPriceService.streamAllPrices(Duration.ofSeconds(1))
            .map(price -> ServerSentEvent.<StockPrice>builder()
                    .id(String.valueOf(eventCounter.incrementAndGet()))
                    .event("stock-price")       // sets "event:" field
                    .data(price)                // serialized as JSON
                    .build());
}
```

**Browser JavaScript:**
```javascript
const source = new EventSource('/sse/stocks');
source.addEventListener('stock-price', (e) => {
    const price = JSON.parse(e.data);
    console.log(price.symbol, price.price);
});
source.onerror = () => console.log('Reconnecting...');
```

**SSE vs WebSocket:**
| Feature | SSE | WebSocket |
|---|---|---|
| Direction | Server → Client only | Full-duplex (both ways) |
| Protocol | HTTP/1.1 | WS upgrade |
| Browser reconnect | Automatic | Manual |
| Load balancer friendly | Yes (regular HTTP) | Needs sticky sessions |
| Use case | Live feeds, notifications, logs | Chat, gaming, collaborative editing |

---

### 2. ServerSentEvent Wrapper

`ServerSentEvent<T>` gives you control over all SSE fields:

```java
// Heartbeat with retry instruction
return Flux.interval(Duration.ofSeconds(1))
        .map(tick -> ServerSentEvent.<String>builder()
                .id(String.valueOf(tick))          // id: — browser uses this for reconnect
                .event("heartbeat")                // event: — client filters by event type
                .data("ping-" + Instant.now())     // data: — can be any serializable object
                .retry(Duration.ofSeconds(3))      // retry: — reconnect delay in ms
                .comment("keep-alive")             // : comment line — ignored by browser
                .build());
```

**The `id:` field is crucial for reconnection:**
When the browser reconnects after a drop, it sends the `Last-Event-ID` header with the last
received ID. Your server can use this to replay missed events (requires persisting events, e.g.
in Redis Streams).

---

### 3. Reactive WebSocket

WebFlux WebSocket handlers work with `Flux` streams instead of callbacks:

```java
@Component
public class ChatWebSocketHandler implements WebSocketHandler {

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        String roomId   = extractParam(session, "room", "general");
        String username = extractParam(session, "username", session.getId());

        chatService.join(roomId, username);

        // ── Inbound: receive messages → parse → publish to room ──────────────
        Mono<Void> inbound = session.receive()
                .map(WebSocketMessage::getPayloadAsText)
                .flatMap(text -> parseMessage(text, roomId, username))
                .doOnNext(chatService::sendMessage)      // publish to Sink
                .doFinally(sig -> chatService.leave(roomId, username))  // cleanup on disconnect
                .then();

        // ── Outbound: subscribe to room messages → serialize → send ──────────
        Mono<Void> outbound = session.send(
                chatService.getMessages(roomId)          // Flux<ChatMessage> from Sink
                        .map(msg -> objectMapper.writeValueAsString(msg))
                        .map(session::textMessage)        // wrap in WebSocketMessage
        );

        // Both run concurrently; session ends when either completes
        return Mono.zip(inbound, outbound).then();
    }
}
```

**Registration in `WebSocketConfig`:**
```java
@Bean
public HandlerMapping webSocketHandlerMapping(
        ChatWebSocketHandler chatHandler,
        StockTickerWebSocketHandler stockHandler,
        EchoWebSocketHandler echoHandler) {

    return new SimpleUrlHandlerMapping(Map.of(
            "/ws/chat",   chatHandler,
            "/ws/stocks", stockHandler,
            "/ws/echo",   echoHandler
    ), -1);   // order -1 = higher priority than default handlers
}

@Bean
public WebSocketHandlerAdapter handlerAdapter() {
    return new WebSocketHandlerAdapter();
}
```

---

### 4. Reactor Sinks — Hot Publisher Broadcast

`Sinks.Many` is a **hot publisher** — it emits items whether or not anyone is subscribed.
Use it to bridge imperative code (a REST call, a Kafka consumer) with reactive subscribers.

```java
@Service
public class ChatService {

    /** Per-room sinks — last 50 messages replayed to new subscribers */
    private final Map<String, Sinks.Many<ChatMessage>> roomSinks = new ConcurrentHashMap<>();

    public Flux<ChatMessage> getMessages(String roomId) {
        return getRoomSink(roomId).asFlux();  // subscribe to the sink as a Flux
    }

    public void sendMessage(ChatMessage message) {
        // Non-blocking publish — returns EmitResult instead of throwing
        Sinks.EmitResult result = getRoomSink(message.getRoomId())
                .tryEmitNext(message);
        if (result.isFailure()) {
            // Handle: log, dead-letter, retry
            log.warn("Failed to emit message: {}", result);
        }
    }

    private Sinks.Many<ChatMessage> getRoomSink(String roomId) {
        return roomSinks.computeIfAbsent(roomId, id ->
                Sinks.many().replay().limit(50));   // replay last 50 to new subscribers
    }
}
```

**Sinks.Many variants:**

| Variant | Behaviour | Use case |
|---|---|---|
| `multicast()` | All current subscribers get each item | Chat, notifications |
| `unicast()` | Only ONE subscriber can subscribe | Single consumer queue |
| `replay().all()` | Replay ALL history to new subscribers | Event log |
| `replay().limit(n)` | Replay last N items to new subscribers | Chat room with history |
| `replay().latest()` | New subscribers get last item only | Last-known state |

**Hot vs Cold:**
- **Cold** (default): `Flux.fromList()` — each subscription replays from the start
- **Hot** (Sinks): items emit regardless of subscribers; late subscribers miss past items
  (unless replay is configured)

---

### 5. RSocket — Request-Response

The simplest RSocket pattern: one request, one response. Equivalent to HTTP GET.

```java
@MessageMapping("stocks.price.{symbol}")
public Mono<StockPrice> getCurrentPrice(@DestinationVariable String symbol) {
    return stockPriceService.getCurrentPrices()
            .filter(p -> p.getSymbol().equalsIgnoreCase(symbol))
            .next()   // take first match
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Unknown symbol: " + symbol)));
}

@MessageMapping("ping")
public Mono<String> ping(@Payload String message) {
    return Mono.just("pong: " + message);
}
```

**Client-side (Spring `RSocketRequester`):**
```java
rSocketRequester
    .route("stocks.price.AAPL")
    .retrieveMono(StockPrice.class)
    .subscribe(price -> System.out.println(price));
```

---

### 6. RSocket — Request-Stream

Client sends one request; server streams many responses until the client cancels.
This is more efficient than polling.

```java
@MessageMapping("stocks.stream.{symbol}")
public Flux<StockPrice> streamStock(@DestinationVariable String symbol) {
    // Returns an infinite Flux — client cancels when done
    return stockPriceService.streamSymbol(symbol.toUpperCase(), Duration.ofMillis(500));
}

@MessageMapping("stocks.stream.all")
public Flux<StockPrice> streamAllStocks() {
    return stockPriceService.streamAllPrices(Duration.ofSeconds(1));
}
```

**Client-side:**
```java
Disposable subscription = rSocketRequester
    .route("stocks.stream.AAPL")
    .retrieveFlux(StockPrice.class)
    .subscribe(price -> System.out.println(price));

// Cancel when done
subscription.dispose();
```

**Backpressure:** RSocket request-stream supports backpressure natively. The client can request
N items at a time via `request(n)` — the server only produces what the client can consume.
This is fundamentally different from SSE/WebSocket where the server just pushes everything.

---

### 7. RSocket — Fire-and-Forget

Client sends a request; server processes it but sends **no response**. Ideal for logging,
analytics, telemetry where acknowledgement isn't needed.

```java
@MessageMapping("notifications.send")
public Mono<Void> sendNotification(@Payload Notification notification) {
    log.info("Fire-and-forget notification for user {}", notification.getTargetUserId());
    notificationService.notify(notification.getTargetUserId(), notification);
    return Mono.empty();   // no response sent back
}
```

**Client-side:**
```java
rSocketRequester
    .route("notifications.send")
    .data(notification)
    .send()   // returns Mono<Void> — completes when sent (not processed)
    .subscribe();
```

**When to use fire-and-forget:**
- Audit logging — send and move on
- Analytics events — high-volume, loss-tolerant
- Side effects that shouldn't block the caller

---

### 8. RSocket — Request-Channel

Both client and server exchange streams of messages. Use for bidirectional protocols.

```java
@MessageMapping("stocks.channel.{symbols}")
public Flux<StockPrice> stockChannel(
        @DestinationVariable String symbols,
        @Payload Flux<String> requests) {   // Flux of incoming requests

    return requests
            .flatMap(symbol -> stockPriceService.getCurrentPrices()
                    .filter(p -> p.getSymbol().equalsIgnoreCase(symbol)));
}
```

**Client-side:**
```java
rSocketRequester
    .route("stocks.channel.batch")
    .data(Flux.just("AAPL", "GOOG", "MSFT"))   // send a stream of symbols
    .retrieveFlux(StockPrice.class)             // receive a stream of prices
    .subscribe(price -> System.out.println(price));
```

**RSocket vs WebSocket vs SSE:**

| Feature | RSocket | WebSocket | SSE |
|---|---|---|---|
| Direction | Both | Both | Server→Client |
| Backpressure | Built-in | None | None |
| Interaction models | 4 models | 1 (raw frames) | 1 (push) |
| Serialization | Pluggable (CBOR, JSON) | Raw bytes | Text/JSON |
| Best for | Service-to-service | Browser chat | Browser feeds |

---

### 9. Reactive REST with WebFlux

WebFlux controllers return `Mono<T>` (0 or 1 item) or `Flux<T>` (0 to N items):

```java
@RestController
@RequestMapping("/api/products")
public class ProductController {

    // Returns entire list as a JSON array — all collected in memory before sending
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<Product> getAllProducts() {
        return productService.getAllProducts();
    }

    // Streaming NDJSON — each product sent as it arrives; back-pressure applied
    @GetMapping(value = "/stream", produces = MediaType.APPLICATION_NDJSON_VALUE)
    public Flux<Product> streamProducts() {
        return productService.streamAllProducts(Duration.ofMillis(100));
    }

    // Single item — 404 if not found (handled by GlobalExceptionHandler)
    @GetMapping("/{id}")
    public Mono<Product> getProduct(@PathVariable Long id) {
        return productService.getProductById(id);
    }

    // Create — returns 201 Created
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Product> createProduct(@Valid @RequestBody Product product) {
        return productService.createProduct(product);
    }
}
```

**`APPLICATION_JSON_VALUE` vs `APPLICATION_NDJSON_VALUE`:**
- `application/json` — collects all `Flux` items, sends one big JSON array
- `application/x-ndjson` (NDJSON) — sends each item as a separate line, streaming;
  client can start processing before the server finishes

---

### 10. R2DBC — Reactive Database

R2DBC is the reactive equivalent of JDBC — all operations return `Mono`/`Flux`.

**Repository:**
```java
@Repository
public interface ProductRepository extends ReactiveCrudRepository<Product, Long> {

    Flux<Product> findByCategory(String category);
    Flux<Product> findByAvailableTrue();
    Flux<Product> findByPriceBetween(double min, double max);
    Mono<Long> countByCategory(String category);
}
```

**Entity:**
```java
@Table("products")   // R2DBC annotation (not JPA @Entity)
public class Product {
    @Id
    private Long id;
    private String name;
    private String category;
    private double price;
    private boolean available;

    @CreatedDate   // requires @EnableR2dbcAuditing
    private LocalDateTime createdAt;
}
```

**Schema initialization:**
```java
@Bean
public ConnectionFactoryInitializer initializer(ConnectionFactory connectionFactory) {
    ConnectionFactoryInitializer init = new ConnectionFactoryInitializer();
    init.setConnectionFactory(connectionFactory);
    init.setDatabasePopulator(new ResourceDatabasePopulator(
            new ClassPathResource("schema.sql"),   // CREATE TABLE
            new ClassPathResource("data.sql")      // INSERT seed data
    ));
    return init;
}
```

**R2DBC vs JDBC in WebFlux:**
- Never use blocking JDBC in a WebFlux app — it ties up the Netty event loop thread
- R2DBC returns `Mono`/`Flux` → integrated into the reactive chain without thread hops
- For PostgreSQL: use `r2dbc-postgresql`; for MySQL: `r2dbc-mysql`

---

### 11. Flux vs Mono Cheat Sheet

| Operator | Description |
|---|---|
| `Flux.just(a, b, c)` | Cold Flux with fixed items |
| `Flux.interval(Duration)` | Infinite Flux emitting 0, 1, 2, … at fixed intervals |
| `Flux.fromIterable(list)` | Cold Flux from a collection |
| `Mono.just(value)` | Mono with a single item |
| `Mono.empty()` | Mono that completes without emitting |
| `Mono.error(ex)` | Mono that terminates with an error |
| `.map(fn)` | Transform each item (sync) |
| `.flatMap(fn)` | Transform each item, fn returns Mono/Flux (async) |
| `.filter(pred)` | Keep only matching items |
| `.take(n)` | Take first N items then cancel |
| `.next()` | Take first item from Flux → Mono |
| `.collectList()` | Collect all Flux items into `Mono<List<T>>` |
| `.switchIfEmpty(fallback)` | If source is empty, subscribe to fallback |
| `.onErrorReturn(default)` | Return default value on error |
| `.doOnNext(action)` | Side effect without changing the item |
| `.doFinally(action)` | Run cleanup regardless of how stream ends |
| `.then()` | Discard items, return `Mono<Void>` |
| `Mono.zip(a, b)` | Combine two Monos when both complete |

---

## REST API Reference

### Products (Reactive REST)

| Method | Endpoint | Content-Type | Description |
|---|---|---|---|
| `GET` | `/api/products` | `application/json` | All products as JSON array |
| `GET` | `/api/products/stream` | `application/x-ndjson` | Streaming NDJSON (one per line) |
| `GET` | `/api/products/{id}` | `application/json` | Single product by ID |
| `GET` | `/api/products?category=Electronics` | `application/json` | Filter by category |
| `GET` | `/api/products/available` | `application/json` | Only available products |
| `GET` | `/api/products/price-range?min=10&max=500` | `application/json` | Filter by price range |
| `GET` | `/api/products/count?category=Electronics` | `application/json` | Count by category |
| `POST` | `/api/products` | `application/json` | Create product (201 Created) |
| `PUT` | `/api/products/{id}` | `application/json` | Update product |
| `DELETE` | `/api/products/{id}` | — | Delete product (204 No Content) |

### SSE Endpoints

| Method | Endpoint | Event Name | Description |
|---|---|---|---|
| `GET` | `/sse/heartbeat` | `heartbeat` | Ping every second |
| `GET` | `/sse/stocks` | `stock-price` | All stock prices every 1s |
| `GET` | `/sse/stocks/{symbol}` | `stock-price` | Single symbol every 500ms |
| `GET` | `/sse/metrics` | metric name | CPU, memory, request rate |
| `GET` | `/sse/notifications/{userId}` | `notification` | Per-user notification stream |

---

## WebSocket Endpoints

| URL | Description |
|---|---|
| `ws://localhost:8080/ws/chat?room=general&username=alice` | Multi-room chat |
| `ws://localhost:8080/ws/stocks` | Server pushes all stock prices |
| `ws://localhost:8080/ws/echo` | Echo server (uppercases your messages) |

**Chat message format (send):**
```json
{ "text": "Hello everyone!" }
```

**Chat message received:**
```json
{
  "type": "CHAT",
  "roomId": "general",
  "sender": "alice",
  "text": "Hello everyone!",
  "timestamp": "2024-01-15T10:30:00Z"
}
```

---

## RSocket Routes

**Transport:** TCP on port `7000` (configure in `application.yml`)

| Route | Interaction | Description |
|---|---|---|
| `stocks.price.{symbol}` | Request-Response | Current price snapshot for a symbol |
| `stocks.info` | Request-Response | Available symbols metadata |
| `ping` | Request-Response | Returns `"pong: <message>"` |
| `stocks.stream.{symbol}` | Request-Stream | Infinite price stream every 500ms |
| `stocks.stream.all` | Request-Stream | All symbols every 1s |
| `notifications.stream.{userId}` | Request-Stream | User notification stream |
| `notifications.send` | Fire-and-Forget | Send notification (no response) |
| `stocks.channel.{symbols}` | Request-Channel | Send symbol names → receive prices |

**Test with RSocket CLI (`rsc`):**
```bash
# Request-Response
rsc --request --route stocks.price.AAPL tcp://localhost:7000

# Request-Stream (infinite)
rsc --stream --route stocks.stream.AAPL tcp://localhost:7000

# Fire-and-Forget
rsc --fnf --route notifications.send --data '{"targetUserId":"user1","title":"Test"}' tcp://localhost:7000
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run Locally

```bash
cd 13-spring-streaming-masterclass
./mvnw spring-boot:run
```

- HTTP server: `http://localhost:8080`
- RSocket server: `tcp://localhost:7000`

### Test SSE in Browser

Open the browser developer console and run:
```javascript
// Stock price stream
const es = new EventSource('http://localhost:8080/sse/stocks/AAPL');
es.addEventListener('stock-price', e => console.log(JSON.parse(e.data)));

// Heartbeat
const hb = new EventSource('http://localhost:8080/sse/heartbeat');
hb.addEventListener('heartbeat', e => console.log('ping:', e.data));
```

### Test WebSocket

```javascript
const ws = new WebSocket('ws://localhost:8080/ws/chat?room=test&username=bob');
ws.onmessage = e => console.log('Received:', JSON.parse(e.data));
ws.send(JSON.stringify({ text: 'Hello WebSocket!' }));
```

### Test REST (cURL)

```bash
# Create a product
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{"name":"Widget","category":"Electronics","price":49.99,"available":true}'

# Stream all products (NDJSON — each line is one JSON object)
curl -N http://localhost:8080/api/products/stream
```

---

## Running the Tests

```bash
# All tests
./mvnw test

# Specific test class
./mvnw test -Dtest=ProductControllerTest
./mvnw test -Dtest=SseControllerTest
./mvnw test -Dtest=StockRSocketControllerTest
./mvnw test -Dtest=ChatServiceTest
```

**WebFlux controller test with `WebTestClient`:**
```java
@WebFluxTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private ProductService productService;

    @Test
    void getAllProducts_returnsFlux() {
        when(productService.getAllProducts()).thenReturn(
            Flux.just(new Product("Widget", "Electronics", 49.99, true)));

        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class)
                .hasSize(1);
    }
}
```

**Reactor testing with `StepVerifier`:**
```java
@Test
void chatService_broadcastsToAllSubscribers() {
    ChatService chatService = new ChatService();
    StepVerifier.create(
            chatService.getMessages("room1").take(1))
            .then(() -> chatService.sendMessage(ChatMessage.chat("room1", "alice", "hello")))
            .expectNextMatches(msg -> msg.getText().equals("hello"))
            .verifyComplete();
}
```

---

## Configuration Reference

```yaml
spring:
  application:
    name: spring-streaming-masterclass
  r2dbc:
    url: r2dbc:h2:mem:///streamingdb?options=DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
    username: sa
  rsocket:
    server:
      port: 7000
      transport: tcp        # tcp | websocket (ws transport for browser RSocket)

server:
  port: 8080
```

### Key Configuration Properties

| Property | Default | Description |
|---|---|---|
| `spring.rsocket.server.port` | `7000` | RSocket TCP server port |
| `spring.rsocket.server.transport` | `tcp` | `tcp` for services, `websocket` for browser |
| `spring.r2dbc.url` | H2 in-memory | Change to `r2dbc:postgresql://...` for PostgreSQL |
| `server.port` | `8080` | HTTP server (WebFlux/Netty) |

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| SSE content type | `SseController.java` | `produces = MediaType.TEXT_EVENT_STREAM_VALUE` — WebFlux handles the chunked keep-alive connection |
| `ServerSentEvent` wrapper | `SseController.java` | Set `id`, `event`, `retry` fields; browser uses `id` for `Last-Event-ID` on reconnect |
| SSE vs WebSocket | — | SSE: server→client, auto-reconnect, load-balancer friendly; WS: bidirectional, more complex |
| `WebSocketHandler.handle()` | `ChatWebSocketHandler.java` | Returns `Mono<Void>` — completes = connection closed; use `Mono.zip(inbound, outbound)` for both directions |
| `Sinks.many().replay().limit(n)` | `ChatService.java` | Hot publisher with history; late WebSocket subscribers receive last N messages |
| `tryEmitNext()` | `ChatService.java` | Non-blocking emit; returns `EmitResult` instead of throwing — thread-safe for concurrent publishers |
| RSocket `@MessageMapping` | `StockRSocketController.java` | Route pattern matching like Spring MVC; `@DestinationVariable` extracts path segments |
| Request-Stream returns `Flux` | `StockRSocketController.java` | Infinite `Flux` until client cancels; server respects backpressure automatically |
| Fire-and-Forget returns `Mono<Void>` | `StockRSocketController.java` | Return `Mono.empty()` — RSocket will not wait for it |
| NDJSON streaming | `ProductController.java` | `APPLICATION_NDJSON_VALUE` — each `Flux` item sent as a newline-delimited JSON object; no buffering |
| R2DBC entity annotation | `Product.java` | `@Table` not `@Entity`; `@Id` from Spring Data; no `@Column` needed by default |
| `@EnableR2dbcAuditing` | `R2dbcConfig.java` | Required for `@CreatedDate`/`@LastModifiedDate` on R2DBC entities |
| Never block in WebFlux | `ProductService.java` | No `Thread.sleep()`, no blocking JDBC — use `Mono.delay()`, R2DBC, reactive Redis |
| `StepVerifier` | test classes | Reactive test DSL; `thenRequest(n)` to test backpressure; `expectError()` for error handling |
