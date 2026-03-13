# 15 — Spring gRPC Masterclass

## What Is This Project?

A **comprehensive Spring gRPC reference** built on Spring Boot 3.2 and
`grpc-spring-boot-starter` (net.devh) that demonstrates all **four gRPC communication
patterns** using a Book management domain.

Everything is driven by a single `.proto` file — the contract between client and server — and
the Maven protobuf plugin generates all the Java stubs automatically.

---

## Why Does It Exist?

| Problem | gRPC Solution |
|---|---|
| REST + JSON is verbose and slow for internal service communication | gRPC uses HTTP/2 + Protocol Buffers — binary wire format, ~10× smaller payloads, multiplexed connections |
| I need to stream data from server to client continuously | Server-streaming RPC — server calls `onNext()` multiple times, client iterates the result |
| I need to stream data from client to server (bulk upload) | Client-streaming RPC — client sends many messages, server responds once on completion |
| I need full-duplex real-time communication | Bidirectional streaming — both sides send messages independently over one connection |
| I have no way to discover what RPCs are available at runtime | gRPC Reflection — enables `grpcurl` and BloomRPC to list services and schemas without a proto file |
| Integration testing gRPC is complex (real network port) | In-process channel — tests run with no network, full service + interceptor stack, fast and reliable |

---

## How Is It Implemented?

```
┌──────────────┐    HTTP/2 + Protobuf     ┌────────────────────────┐
│  gRPC Client │  ─────────────────────►  │  gRPC Server (port 9090)│
│  (Blocking/  │                          │                        │
│   Async stub)│  ◄─────────────────────  │  @GrpcService          │
└──────────────┘                          │  BookGrpcService       │
                                          │  extends               │
                                          │  BookServiceGrpc       │
                                          │   .BookServiceImplBase │
                                          └──────────┬─────────────┘
                                                     │
                                         ┌───────────▼────────────┐
                                         │  Interceptor chain      │
                                         │  @GrpcGlobalServer      │
                                         │  Interceptor            │
                                         │  (LoggingServer         │
                                         │   Interceptor)          │
                                         └───────────┬─────────────┘
                                                     │
                                         ┌───────────▼────────────┐
                                         │  Spring Data JPA / H2  │
                                         └────────────────────────┘

Code generation (build time):
  book.proto
      │  protobuf-maven-plugin
      ▼
  BookServiceGrpc.java        ← generated stubs
  Book.java, BookRequest.java ← generated message classes
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Proto Contract](#proto-contract)
4. [Core Concepts](#core-concepts)
   - [Proto File + Code Generation](#1-proto-file--code-generation)
   - [Unary RPC](#2-unary-rpc)
   - [Server-Streaming RPC](#3-server-streaming-rpc)
   - [Client-Streaming RPC](#4-client-streaming-rpc)
   - [Bidirectional Streaming RPC](#5-bidirectional-streaming-rpc)
   - [@GrpcGlobalServerInterceptor](#6-grpcglobalserverinterceptor)
   - [gRPC Status Codes and Error Handling](#7-grpc-status-codes-and-error-handling)
   - [gRPC Reflection](#8-grpc-reflection)
   - [In-Process Channel Testing](#9-in-process-channel-testing)
5. [API Reference](#api-reference)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Configuration Reference](#configuration-reference)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| grpc-server-spring-boot-starter | 3.1.0 | Auto-wires `@GrpcService` beans into Netty gRPC server |
| grpc-client-spring-boot-starter | 3.1.0 | `@GrpcClient` injection for typed client stubs |
| protobuf-java | 3.25.3 | Protobuf runtime (messages, enums, builders) |
| grpc-java | 1.62.2 | Core gRPC framework (channels, stubs, interceptors) |
| protobuf-maven-plugin | — | Compiles `.proto` → Java during `generate-sources` phase |
| os-maven-plugin | — | Detects OS/arch for protoc binary download |
| Spring Data JPA + H2 | 3.2.3 | Persistence (in-memory DB) |
| Java | 21 | LTS runtime |

---

## Project Structure

```
15-spring-grpc-masterclass/
└── src/
    ├── main/
    │   ├── proto/
    │   │   └── book.proto            # Service contract — all messages + service RPCs
    │   ├── java/com/grpc/
    │   │   ├── SpringGrpcApplication.java
    │   │   ├── config/
    │   │   │   └── SecurityConfig.java     # Permit-all (no auth for demo)
    │   │   ├── entity/
    │   │   │   └── BookEntity.java         # JPA entity (id, title, author, isbn, price, genre)
    │   │   ├── repository/
    │   │   │   └── BookRepository.java     # JpaRepository + findByGenre
    │   │   ├── service/
    │   │   │   └── BookGrpcService.java    # @GrpcService; all 4 RPC patterns
    │   │   └── interceptor/
    │   │       └── LoggingServerInterceptor.java  # @GrpcGlobalServerInterceptor
    │   └── resources/
    │       └── application.yml
    └── test/
        └── java/com/grpc/
            ├── integration/
            │   └── BookGrpcIntegrationTest.java  # in-process channel tests
            └── service/
                └── BookGrpcServiceTest.java      # unit tests
```

---

## Proto Contract

```protobuf
syntax = "proto3";
package book;
option java_package = "com.grpc.proto";
option java_multiple_files = true;

enum Genre { UNKNOWN=0; FICTION=1; NON_FICTION=2; SCIENCE=3; TECHNOLOGY=4; HISTORY=5; }

message Book { int64 id=1; string title=2; string author=3; string isbn=4; double price=5; Genre genre=6; bool available=7; }

message GetBookRequest    { int64 id = 1; }
message CreateBookRequest { string title=1; string author=2; string isbn=3; double price=4; Genre genre=5; }
message UpdateBookRequest { int64 id=1; string title=2; string author=3; double price=4; }
message DeleteBookRequest { int64 id = 1; }
message DeleteBookResponse{ bool success=1; string message=2; }
message ListBooksRequest  { Genre genre=1; int32 page_size=2; }
message CreateBooksResponse{ int32 created_count=1; string message=2; }
message BookChatMessage   { string user=1; string message=2; }

service BookService {
  rpc GetBook    (GetBookRequest)               returns (Book);                    // Unary
  rpc CreateBook (CreateBookRequest)            returns (Book);                    // Unary
  rpc UpdateBook (UpdateBookRequest)            returns (Book);                    // Unary
  rpc DeleteBook (DeleteBookRequest)            returns (DeleteBookResponse);      // Unary
  rpc ListBooks  (ListBooksRequest)             returns (stream Book);             // Server-streaming
  rpc CreateBooks(stream CreateBookRequest)     returns (CreateBooksResponse);     // Client-streaming
  rpc BookChat   (stream BookChatMessage)       returns (stream BookChatMessage);  // Bidi-streaming
}
```

---

## Core Concepts

### 1. Proto File + Code Generation

The `.proto` file is the **single source of truth** for the API. The Maven build compiles it
into Java before `compile` phase:

```xml
<!-- pom.xml — protobuf plugin configuration -->
<plugin>
  <groupId>com.github.os72</groupId>
  <artifactId>protoc-jar-maven-plugin</artifactId>
  <executions>
    <execution>
      <phase>generate-sources</phase>
      <goals><goal>run</goal></goals>
      <configuration>
        <protocVersion>3.25.3</protocVersion>
        <inputDirectories>
          <include>src/main/proto</include>
        </inputDirectories>
      </configuration>
    </execution>
  </executions>
</plugin>
```

**Generated files in `target/generated-sources/protobuf/`:**
- `Book.java`, `CreateBookRequest.java` — immutable Protobuf message classes with builders
- `BookServiceGrpc.java` — contains the `ImplBase` abstract class to extend +
  `BlockingStub` / `AsyncStub` / `FutureStub` for clients

**Key proto3 rules:**
- Field numbers (e.g., `int64 id = 1`) are **wire identifiers** — never change them in a published API
- `proto3` defaults: all fields optional, missing fields return default (`0`, `""`, `false`)
- `enum` first value must be `0` (= "unknown/unset") — used as default when field is missing

---

### 2. Unary RPC

One request → one response. The most common pattern, equivalent to a REST HTTP call.

```java
@GrpcService
@Transactional
public class BookGrpcService extends BookServiceGrpc.BookServiceImplBase {

    // GetBook — find by ID, return NOT_FOUND status if missing
    @Override
    public void getBook(GetBookRequest request, StreamObserver<Book> responseObserver) {
        bookRepository.findById(request.getId())
                .ifPresentOrElse(
                        entity -> {
                            responseObserver.onNext(toProto(entity));   // send one response
                            responseObserver.onCompleted();             // signal end of stream
                        },
                        () -> responseObserver.onError(
                                Status.NOT_FOUND
                                        .withDescription("Book not found: " + request.getId())
                                        .asRuntimeException()
                        )
                );
    }

    // CreateBook — validate, save, return created entity
    @Override
    public void createBook(CreateBookRequest request, StreamObserver<Book> responseObserver) {
        if (request.getTitle().isBlank()) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT
                            .withDescription("Title must not be blank")
                            .asRuntimeException());
            return;
        }
        BookEntity saved = bookRepository.save(fromRequest(request));
        responseObserver.onNext(toProto(saved));
        responseObserver.onCompleted();
    }
}
```

**`@GrpcService`** registers the class with the Netty gRPC server.  
**`StreamObserver<T>`** is the callback interface for sending responses — call `onNext()` once
for unary, multiple times for streaming, then `onCompleted()`. Call `onError()` instead if
something goes wrong — never throw exceptions directly.

---

### 3. Server-Streaming RPC

One request → **stream of responses** from server. Useful for returning large result sets,
streaming database results, or real-time feeds.

```java
// Proto: rpc ListBooks (ListBooksRequest) returns (stream Book);
@Override
public void listBooks(ListBooksRequest request, StreamObserver<Book> responseObserver) {
    List<BookEntity> books = request.getGenre() == Genre.UNKNOWN
            ? bookRepository.findAll()
            : bookRepository.findByGenre(request.getGenre().name());

    int limit = request.getPageSize() > 0 ? request.getPageSize() : Integer.MAX_VALUE;

    books.stream()
            .limit(limit)
            .forEach(b -> responseObserver.onNext(toProto(b)));  // send each book

    responseObserver.onCompleted();   // signal end of stream
}
```

**Client-side consumption (blocking stub):**
```java
Iterator<Book> books = stub.listBooks(
    ListBooksRequest.newBuilder().setGenre(Genre.FICTION).setPageSize(100).build()
);
books.forEachRemaining(book -> System.out.println(book.getTitle()));
```

**grpcurl:**
```bash
grpcurl -plaintext -d '{"genre": "FICTION", "page_size": 10}' \
  localhost:9090 book.BookService/ListBooks
```

---

### 4. Client-Streaming RPC

**Stream of requests** from client → one response from server. Useful for bulk ingestion,
aggregation, or progress reporting.

```java
// Proto: rpc CreateBooks (stream CreateBookRequest) returns (CreateBooksResponse);
@Override
public StreamObserver<CreateBookRequest> createBooks(
        StreamObserver<CreateBooksResponse> responseObserver) {

    // Return a StreamObserver that handles the incoming stream
    return new StreamObserver<>() {
        private int count = 0;

        @Override
        public void onNext(CreateBookRequest req) {
            // Called once per message from the client
            bookRepository.save(fromRequest(req));
            count++;
        }

        @Override
        public void onError(Throwable t) {
            log.error("Error in createBooks stream", t);
        }

        @Override
        public void onCompleted() {
            // Called when the client signals it's done sending
            // Now send the single response
            responseObserver.onNext(CreateBooksResponse.newBuilder()
                    .setCreatedCount(count)
                    .setMessage("Successfully created " + count + " books")
                    .build());
            responseObserver.onCompleted();
        }
    };
}
```

**grpcurl (each `-d` is a separate message in the stream):**
```bash
grpcurl -plaintext \
  -d '{"title":"Book A","author":"Author 1","genre":"FICTION","price":10.0}
      {"title":"Book B","author":"Author 2","genre":"SCIENCE","price":15.0}' \
  localhost:9090 book.BookService/CreateBooks
```

---

### 5. Bidirectional Streaming RPC

Both sides send **independent streams** simultaneously. Useful for chat, real-time
collaborative editing, or interactive query protocols.

```java
// Proto: rpc BookChat (stream BookChatMessage) returns (stream BookChatMessage);
@Override
public StreamObserver<BookChatMessage> bookChat(
        StreamObserver<BookChatMessage> responseObserver) {

    return new StreamObserver<>() {
        @Override
        public void onNext(BookChatMessage msg) {
            log.debug("Chat from {}: {}", msg.getUser(), msg.getMessage());
            // Server can respond asynchronously — or immediately echo
            responseObserver.onNext(BookChatMessage.newBuilder()
                    .setUser("server")
                    .setMessage("📚 Echo: " + msg.getMessage())
                    .build());
        }

        @Override
        public void onError(Throwable t) {
            log.error("Error in bookChat stream", t);
        }

        @Override
        public void onCompleted() {
            responseObserver.onCompleted();  // close server's outbound stream
        }
    };
}
```

---

### 6. `@GrpcGlobalServerInterceptor`

Server interceptors execute for **every** RPC call — logging, authentication, metrics,
tracing. Annotating with `@GrpcGlobalServerInterceptor` auto-registers the interceptor
without manual configuration.

```java
@GrpcGlobalServerInterceptor   // applies to all @GrpcService beans
public class LoggingServerInterceptor implements ServerInterceptor {

    public static final Metadata.Key<String> REQUEST_ID_KEY =
            Metadata.Key.of("x-request-id", Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {

        String method = call.getMethodDescriptor().getFullMethodName(); // "book.BookService/GetBook"
        String requestId = headers.get(REQUEST_ID_KEY);   // from gRPC metadata (= headers)
        long startNs = System.nanoTime();

        log.info("gRPC → {} [requestId={}]", method, requestId);

        // Wrap the call to intercept the response status
        ServerCall<ReqT, RespT> wrappedCall = new ForwardingServerCall.SimpleForwardingServerCall<>(call) {
            @Override
            public void close(Status status, Metadata trailers) {
                long ms = (System.nanoTime() - startNs) / 1_000_000;
                if (status.isOk()) {
                    log.info("gRPC ← {} OK [{}ms]", method, ms);
                } else {
                    log.warn("gRPC ← {} {} [{}ms] — {}", method, status.getCode(), ms, status.getDescription());
                }
                super.close(status, trailers);
            }
        };
        return next.startCall(wrappedCall, headers);
    }
}
```

**Interceptor use cases:**
- Authentication — extract JWT from `Metadata`, validate, populate `Context`
- Rate limiting — count calls per client IP from metadata
- Distributed tracing — extract/inject trace context from metadata
- Logging — method name, duration, status (as shown above)

---

### 7. gRPC Status Codes and Error Handling

gRPC has a fixed set of status codes — never throw raw Java exceptions from a gRPC service.

```java
// NOT_FOUND — resource doesn't exist
responseObserver.onError(
    Status.NOT_FOUND
        .withDescription("Book not found: " + id)
        .withCause(originalException)    // logged server-side, NOT sent to client
        .asRuntimeException()
);

// INVALID_ARGUMENT — bad input from client
responseObserver.onError(
    Status.INVALID_ARGUMENT
        .withDescription("Title must not be blank")
        .asRuntimeException()
);

// ALREADY_EXISTS — duplicate resource
responseObserver.onError(
    Status.ALREADY_EXISTS
        .withDescription("ISBN already registered: " + isbn)
        .asRuntimeException()
);
```

**Common gRPC Status Codes:**

| Code | Meaning | HTTP Equivalent |
|---|---|---|
| `OK` | Success | 200 |
| `CANCELLED` | Client cancelled the request | — |
| `INVALID_ARGUMENT` | Bad request from client | 400 |
| `NOT_FOUND` | Resource doesn't exist | 404 |
| `ALREADY_EXISTS` | Duplicate resource | 409 |
| `PERMISSION_DENIED` | Authorization failure | 403 |
| `UNAUTHENTICATED` | No/invalid credentials | 401 |
| `RESOURCE_EXHAUSTED` | Rate limit / quota exceeded | 429 |
| `UNIMPLEMENTED` | RPC not implemented | 501 |
| `INTERNAL` | Unexpected server error | 500 |
| `UNAVAILABLE` | Server not ready | 503 |

---

### 8. gRPC Reflection

gRPC reflection lets clients discover services and methods at runtime without having the
`.proto` file — essential for tools like `grpcurl` and BloomRPC.

```yaml
grpc:
  server:
    port: 9090
    reflection-service-enabled: true   # enable gRPC reflection
```

**Using `grpcurl`:**
```bash
# Install grpcurl
brew install grpcurl

# List all services
grpcurl -plaintext localhost:9090 list

# Describe a service
grpcurl -plaintext localhost:9090 describe book.BookService

# Call GetBook
grpcurl -plaintext -d '{"id": 1}' \
  localhost:9090 book.BookService/GetBook

# Call ListBooks (server streaming — returns all)
grpcurl -plaintext -d '{"genre": "FICTION"}' \
  localhost:9090 book.BookService/ListBooks

# With custom metadata header
grpcurl -plaintext \
  -H 'x-request-id: my-req-123' \
  -d '{"id": 1}' \
  localhost:9090 book.BookService/GetBook
```

---

### 9. In-Process Channel Testing

The cleanest way to test gRPC services — no network port needed, full interceptor stack,
runs as fast as unit tests.

```java
@SpringBootTest(properties = {
    "grpc.server.in-process-name=test",  // starts an in-process (no-network) gRPC server
    "grpc.server.port=-1",               // disable the real network listener
    "grpc.client.inProcess.address=in-process:test",    // client connects to in-process server
    "grpc.client.inProcess.negotiation-type=PLAINTEXT"
})
@ActiveProfiles("test")
class BookGrpcIntegrationTest {

    @GrpcClient("inProcess")   // inject typed blocking stub
    private BookServiceGrpc.BookServiceBlockingStub stub;

    @Autowired
    private BookRepository bookRepository;

    @BeforeEach
    void clearDb() { bookRepository.deleteAll(); }

    @Test
    void createAndGetBook() {
        Book created = stub.createBook(CreateBookRequest.newBuilder()
                .setTitle("Domain-Driven Design")
                .setAuthor("Eric Evans")
                .setGenre(Genre.TECHNOLOGY)
                .setPrice(49.99)
                .build());

        assertThat(created.getId()).isPositive();

        Book fetched = stub.getBook(GetBookRequest.newBuilder()
                .setId(created.getId()).build());
        assertThat(fetched.getAuthor()).isEqualTo("Eric Evans");
    }

    @Test
    void listBooks_serverStreaming() {
        stub.createBook(CreateBookRequest.newBuilder().setTitle("A").setGenre(Genre.FICTION).setPrice(1.0).build());
        stub.createBook(CreateBookRequest.newBuilder().setTitle("B").setGenre(Genre.FICTION).setPrice(2.0).build());
        stub.createBook(CreateBookRequest.newBuilder().setTitle("C").setGenre(Genre.SCIENCE).setPrice(3.0).build());

        List<Book> fictionBooks = new ArrayList<>();
        stub.listBooks(ListBooksRequest.newBuilder().setGenre(Genre.FICTION).build())
                .forEachRemaining(fictionBooks::add);   // blocking iteration

        assertThat(fictionBooks).hasSize(2);
        assertThat(fictionBooks).allMatch(b -> b.getGenre() == Genre.FICTION);
    }
}
```

**Three stub types:**
- `BlockingStub` — synchronous; blocks the calling thread; simple for tests and sequential code
- `AsyncStub` — callback-based; non-blocking; use for streaming or async patterns
- `FutureStub` — `ListenableFuture` based; good for parallel unary calls

---

## API Reference

### RPC Summary

| RPC | Pattern | Port | Description |
|---|---|---|---|
| `GetBook` | Unary | 9090 | Get book by ID |
| `CreateBook` | Unary | 9090 | Create a new book |
| `UpdateBook` | Unary | 9090 | Update title/author/price |
| `DeleteBook` | Unary | 9090 | Delete by ID |
| `ListBooks` | Server-streaming | 9090 | Stream books filtered by genre |
| `CreateBooks` | Client-streaming | 9090 | Bulk create, returns count |
| `BookChat` | Bidirectional | 9090 | Echo chat messages |

### Quick `grpcurl` Reference

```bash
# Create a book
grpcurl -plaintext -d '{"title":"Clean Code","author":"Robert Martin","genre":"TECHNOLOGY","price":45.99}' \
  localhost:9090 book.BookService/CreateBook

# Get book by ID
grpcurl -plaintext -d '{"id":1}' localhost:9090 book.BookService/GetBook

# Update book
grpcurl -plaintext -d '{"id":1,"title":"Clean Code (2nd Ed)","price":49.99}' \
  localhost:9090 book.BookService/UpdateBook

# Delete book
grpcurl -plaintext -d '{"id":1}' localhost:9090 book.BookService/DeleteBook

# Stream all TECHNOLOGY books
grpcurl -plaintext -d '{"genre":"TECHNOLOGY","page_size":50}' \
  localhost:9090 book.BookService/ListBooks
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Build and Run

```bash
cd 15-spring-grpc-masterclass

# Build (compiles proto → Java, then compiles the project)
./mvnw clean compile

# Run
./mvnw spring-boot:run
```

The gRPC server listens on **port 9090** (binary protocol).
The Spring HTTP server (Actuator) listens on **port 8095**.

### Verify

```bash
# Check gRPC server is up
grpcurl -plaintext localhost:9090 list
# Expected output: book.BookService, grpc.reflection.v1alpha.ServerReflection

# Create a book
grpcurl -plaintext \
  -d '{"title":"Clean Code","author":"Robert Martin","genre":"TECHNOLOGY","price":45.99}' \
  localhost:9090 book.BookService/CreateBook
```

---

## Running the Tests

```bash
# All tests (in-process — no network required)
./mvnw test

# Integration tests only
./mvnw test -Dtest="BookGrpcIntegrationTest"
```

---

## Configuration Reference

```yaml
server:
  port: 8095        # HTTP (Actuator, health)

grpc:
  server:
    port: 9090                       # gRPC binary listener (Netty)
    reflection-service-enabled: true # grpcurl discovery

spring:
  datasource:
    url: jdbc:h2:mem:grpcdb;DB_CLOSE_DELAY=-1
  jpa:
    hibernate:
      ddl-auto: create-drop
```

### TLS/mTLS (production)

```yaml
grpc:
  server:
    port: 9443
    security:
      certificate-chain: file:server-cert.pem
      private-key: file:server-key.pem
      # mTLS — require client certificate:
      client-auth: REQUIRE
      trust-certificate-collection: file:ca-cert.pem
```

### gRPC Client Configuration

```yaml
grpc:
  client:
    order-service:                        # name used in @GrpcClient("order-service")
      address: static://localhost:9090    # or discovery://order-service
      negotiation-type: TLS
      security:
        trust-certificate-collection: file:ca-cert.pem
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Proto contract | `book.proto` | Field numbers are the wire identity — never change or reuse them once published |
| Code generation | `pom.xml` + `target/generated-sources` | `protoc` generates `ImplBase`, `BlockingStub`, `AsyncStub`, `FutureStub` from the proto |
| `@GrpcService` | `BookGrpcService.java` | Extends `BookServiceGrpc.BookServiceImplBase`; registered automatically with Netty server |
| Unary RPC | `BookGrpcService.java` | Call `onNext()` once, then `onCompleted()`; use `onError()` with typed `Status` codes — never throw |
| Server-streaming | `BookGrpcService.java` `listBooks()` | Call `onNext()` multiple times, then `onCompleted()`; client iterates via `Iterator<T>` |
| Client-streaming | `BookGrpcService.java` `createBooks()` | Return a `StreamObserver<Request>` from the method; call response's `onNext` in `onCompleted` |
| Bidirectional | `BookGrpcService.java` `bookChat()` | Return a `StreamObserver<Request>`; respond in `onNext` — both sides independent |
| `@GrpcGlobalServerInterceptor` | `LoggingServerInterceptor.java` | Wraps all RPCs; extract `Metadata` (headers) for request-ID, auth, tracing |
| `Status` codes | `BookGrpcService.java` | Typed error codes (`NOT_FOUND`, `INVALID_ARGUMENT`...) — never use raw HTTP status in gRPC |
| gRPC Reflection | `application.yml` | `reflection-service-enabled: true` — enables `grpcurl list` without a proto file |
| In-process testing | `BookGrpcIntegrationTest.java` | `grpc.server.in-process-name=test` + `grpc.server.port=-1` — full stack, no network |
| `@GrpcClient` | `BookGrpcIntegrationTest.java` | Spring-managed stub injection; configured via `application.yml` `grpc.client.<name>` |
| Proto3 defaults | `book.proto` | Missing fields return default values (`0`, `""`, `false`) — use `hasField()` for optional semantics |
