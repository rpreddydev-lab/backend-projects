# 14 — Spring GraphQL Masterclass

## What Is This Project?

A **comprehensive Spring for GraphQL reference** built on Spring Boot 3.2 that covers
schema-first GraphQL design — from basic queries and mutations to subscriptions,
cursor-based pagination, DataLoader N+1 prevention, custom scalars, and error handling.

The domain is a **Book/Author/Post/Comment** publishing platform — a realistic graph of
related entities that exercises every GraphQL feature naturally.

---

## Why Does It Exist?

| Common Problem | Solution Shown Here |
|---|---|
| "GraphQL returns N+1 DB queries for nested fields" | `@BatchMapping` + `DataLoader` — resolves `Book.author` for a full list in one batch query |
| "I need real-time updates over GraphQL" | `@SubscriptionMapping` with Reactor `Sinks` — push `Book` events over WebSocket |
| "I want to return business errors, not HTTP 400/404" | Mutation payload `errors` field + `UserError` type — errors as data |
| "I don't know which fields to fetch — I over-fetch or under-fetch" | Cursor-based pagination (`BookConnection` / `Edge` / `PageInfo`) with optional `BookFilter` |
| "How do I test GraphQL without a full HTTP stack?" | `@GraphQlTest` slice + `GraphQlTester` — exercises schema + resolvers without loading JPA |
| "Custom scalar types (Date, UUID) don't work out of the box" | `RuntimeWiringConfigurer` + `ExtendedScalars.Date` from graphql-java-extended-scalars |
| "Exception stack traces leak in GraphQL error responses" | `DataFetcherExceptionResolverAdapter` maps exceptions to typed GraphQL errors |

---

## How Is It Implemented?

```
Client (GraphiQL / app)
        │
        │  POST /graphql        (Queries + Mutations)
        │  WS  /graphql/ws      (Subscriptions — graphql-ws protocol)
        ▼
┌────────────────────────────┐
│   Spring GraphQL Engine    │
│   schema.graphqls → SDL    │
└──────┬─────────────────────┘
       │
   ┌───┴──────────────────────────────────────────┐
   │  @QueryMapping      @MutationMapping          │
   │  @SchemaMapping     @SubscriptionMapping      │
   │  @BatchMapping      @DestinationVariable      │
   └───┬──────────────────────────────────────────┘
       │
   ┌───▼──────────┐    ┌─────────────────────┐
   │  BookService │    │  GraphQlConfig       │
   │  AuthorService│   │  BatchLoaderRegistry │
   │  PostService  │   │  DataLoader (author) │
   └───┬──────────┘    └─────────────────────┘
       │
   ┌───▼──────────┐
   │  JPA / H2    │
   └──────────────┘

Subscription flow:
  createBook mutation
       │  bookSink.tryEmitNext(book)
       ▼
  Sinks.Many<Book>  ──►  @SubscriptionMapping bookCreated()
                              │  Flux<Book>
                              ▼
                        WebSocket clients
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [GraphQL Schema](#graphql-schema)
4. [Core Concepts](#core-concepts)
   - [Schema-First Design](#1-schema-first-design)
   - [@QueryMapping](#2-querymapping)
   - [@MutationMapping + Mutation Payload Pattern](#3-mutationmapping--mutation-payload-pattern)
   - [@SubscriptionMapping](#4-subscriptionmapping)
   - [@BatchMapping — N+1 Prevention](#5-batchmapping--n1-prevention)
   - [DataLoader via BatchLoaderRegistry](#6-dataloader-via-batchloaderregistry)
   - [@SchemaMapping — Nested Field Resolvers](#7-schemamapping--nested-field-resolvers)
   - [Cursor-Based Pagination (Connection Pattern)](#8-cursor-based-pagination-connection-pattern)
   - [Custom Scalars](#9-custom-scalars)
   - [Exception Handling](#10-exception-handling)
   - [@GraphQlTest Slice Testing](#11-graphqltest-slice-testing)
5. [GraphQL API Reference](#graphql-api-reference)
6. [Running the Application](#running-the-application)
7. [Running the Tests](#running-the-tests)
8. [Configuration Reference](#configuration-reference)
9. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| spring-boot-starter-graphql | 3.2.3 | GraphQL engine, schema loading, controller wiring |
| spring-boot-starter-websocket | 3.2.3 | WebSocket transport for subscriptions |
| graphql-java-extended-scalars | 22.0 | `Date`, `DateTime`, `UUID`, `JSON` custom scalars |
| Spring Data JPA | 3.2.3 | Persistence layer (Author, Book, Post, Comment entities) |
| H2 Database | 2.x | In-memory database for development |
| Spring Boot Test | 3.2.3 | `@GraphQlTest` slice + `GraphQlTester` |
| Java | 21 | LTS runtime |

---

## Project Structure

```
14-spring-graphql-masterclass/
└── src/
    ├── main/
    │   ├── java/com/graphql/
    │   │   ├── SpringGraphQlApplication.java
    │   │   ├── config/
    │   │   │   ├── GraphQlConfig.java          # DataLoader registration; custom Date scalar
    │   │   │   └── SubscriptionConfig.java     # Sinks.Many<Book> bean for subscription broadcast
    │   │   ├── controller/
    │   │   │   ├── AuthorController.java       # @QueryMapping + @MutationMapping for Author
    │   │   │   ├── BookController.java         # books/book queries, mutations, @BatchMapping
    │   │   │   └── PostController.java         # posts/post queries, mutations, @SubscriptionMapping
    │   │   ├── entity/
    │   │   │   ├── Author.java                 # @Entity; @OneToMany(books, posts)
    │   │   │   ├── Book.java                   # @Entity; @ManyToOne(author); Genre enum
    │   │   │   ├── Post.java                   # @Entity; Status enum (DRAFT/PUBLISHED/ARCHIVED)
    │   │   │   └── Comment.java                # @Entity; @ManyToOne(post)
    │   │   ├── dto/
    │   │   │   ├── BookDto.java                # CreateBookInput, UpdateBookInput, BookFilter, UserError
    │   │   │   └── ConnectionDto.java          # BookConnection, Edge<T>, PageInfo
    │   │   ├── service/
    │   │   │   ├── AuthorService.java
    │   │   │   ├── BookService.java            # findAll(filter, first, after) cursor pagination
    │   │   │   └── PostService.java
    │   │   ├── repository/
    │   │   │   ├── AuthorRepository.java
    │   │   │   ├── BookRepository.java
    │   │   │   ├── PostRepository.java
    │   │   │   └── CommentRepository.java
    │   │   └── exception/
    │   │       └── GraphQlExceptionHandler.java  # DataFetcherExceptionResolverAdapter
    │   └── resources/
    │       ├── graphql/
    │       │   └── schema.graphqls             # Full SDL schema definition
    │       └── application.yml                 # Port 8091; graphiql.enabled=true
    └── test/
        ├── controller/
        │   ├── BookControllerGraphQlTest.java  # @GraphQlTest slice tests
        │   └── AuthorControllerGraphQlTest.java
        └── service/
            └── BookServiceTest.java
```

---

## GraphQL Schema

```graphql
# Custom scalar — java.time.LocalDate via ExtendedScalars
scalar Date

enum BookGenre { FICTION NON_FICTION SCIENCE BIOGRAPHY TECHNOLOGY HISTORY }
enum PostStatus { DRAFT PUBLISHED ARCHIVED }

type Author {
    id: ID!
    name: String!
    email: String!
    bio: String
    books: [Book!]!      # resolved via @SchemaMapping
    bookCount: Int!
    posts: [Post!]!
}

type Book {
    id: ID!
    title: String!
    genre: BookGenre!
    publishedDate: Date  # custom scalar
    pages: Int
    rating: Float
    author: Author!      # resolved via @BatchMapping (DataLoader)
}

type Post {
    id: ID!
    title: String!
    content: String!
    status: PostStatus!
    createdAt: String!
    author: Author!      # resolved via @SchemaMapping
    comments: [Comment!]!
    commentCount: Int!
}

# Cursor-based pagination (Relay Connection spec)
type BookConnection {
    edges: [BookEdge!]!
    pageInfo: PageInfo!
    totalCount: Int!
}
type BookEdge { node: Book!; cursor: String! }
type PageInfo { hasNextPage: Boolean!; hasPreviousPage: Boolean!; startCursor: String; endCursor: String }

# Mutation payload pattern — errors as data
type BookPayload  { book: Book;   errors: [UserError!]! }
type AuthorPayload{ author: Author; errors: [UserError!]! }
type UserError    { message: String!; code: String; field: [String!]! }

input BookFilter { genre: BookGenre; authorId: ID; minRating: Float }
input CreateBookInput { title: String!; genre: BookGenre!; authorId: ID!; publishedDate: Date; pages: Int; rating: Float }

type Query {
    authors: [Author!]!
    author(id: ID!): Author
    books(filter: BookFilter, first: Int, after: String): BookConnection!
    book(id: ID!): Book
    posts(status: PostStatus): [Post!]!
    post(id: ID!): Post
}

type Mutation {
    createBook(input: CreateBookInput!): BookPayload!
    updateBook(id: ID!, input: UpdateBookInput!): BookPayload!
    deleteBook(id: ID!): Boolean!
    createAuthor(input: CreateAuthorInput!): AuthorPayload!
    createPost(input: CreatePostInput!): PostPayload!
    publishPost(id: ID!): PostPayload!
}

type Subscription {
    bookCreated: Book!
    bookCreatedByAuthor(authorId: ID!): Book!
}
```

---

## Core Concepts

### 1. Schema-First Design

Spring for GraphQL uses **schema-first** — you write the SDL (`.graphqls`) first, then wire
Java methods to it. Place schema files in `src/main/resources/graphql/` — Spring auto-loads
all `*.graphqls` files there.

**Advantages of schema-first:**
- Contract is explicit and language-agnostic
- Frontend teams can work from the schema before backend is done
- Introspection reflects the real contract, not annotations
- Multiple `.graphqls` files are merged — split by domain (books.graphqls, users.graphqls)

**Auto-loading** (Spring Boot autoconfiguration):
```yaml
spring:
  graphql:
    schema:
      locations: classpath:graphql/**/  # default — scans all .graphqls files recursively
    graphiql:
      enabled: true   # enables the interactive GraphiQL IDE at /graphiql
```

---

### 2. `@QueryMapping`

Maps a Java method to a `Query` type field in the schema. The method name must match the
field name (or use `name` attribute).

```java
@Controller
public class BookController {

    // Matches: type Query { books(filter: BookFilter, first: Int, after: String): BookConnection! }
    @QueryMapping
    public BookConnection books(@Argument BookFilter filter,
                                @Argument Integer first,
                                @Argument String after) {
        return bookService.findAll(filter, first, after);
    }

    // Matches: type Query { book(id: ID!): Book }
    @QueryMapping
    public Book book(@Argument Long id) {
        return bookService.findById(id);
    }
}
```

**`@Argument`** binds the GraphQL argument to a Java parameter.  
For complex input types (like `BookFilter`), Spring GraphQL deserializes the GraphQL map
into the Java record/class automatically using Jackson.

---

### 3. `@MutationMapping` + Mutation Payload Pattern

```java
// Matches: type Mutation { createBook(input: CreateBookInput!): BookPayload! }
@MutationMapping
public Map<String, Object> createBook(@Argument CreateBookInput input) {
    try {
        Book book = bookService.create(input);
        bookSink.tryEmitNext(book);   // notify subscription subscribers
        return Map.of("book", book, "errors", List.of());
    } catch (NoSuchElementException ex) {
        // Return error as data — not as a GraphQL top-level error
        UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("authorId"));
        return Map.of("errors", List.of(error));
    }
}
```

**Mutation Payload Pattern — "errors as data":**

Instead of relying on HTTP 400/404 status codes (which GraphQL doesn't use natively), return
a payload type that can carry either the result **or** errors:

```graphql
type BookPayload {
    book: Book          # null when there's an error
    errors: [UserError!]!   # empty list on success
}
```

**Client handles both cases with one query:**
```graphql
mutation CreateBook($input: CreateBookInput!) {
  createBook(input: $input) {
    book { id title }
    errors { message code field }
  }
}
```

This is the recommended pattern from the GraphQL spec for user-facing validation errors.
Top-level GraphQL errors (from `DataFetcherExceptionResolverAdapter`) are reserved for
system/infrastructure errors.

---

### 4. `@SubscriptionMapping`

GraphQL subscriptions push real-time events to clients over WebSocket.

```java
// SubscriptionConfig.java — shared Sink bean
@Configuration
public class SubscriptionConfig {
    @Bean
    public Sinks.Many<Book> bookSink() {
        return Sinks.many().multicast().onBackpressureBuffer();
    }
}

// PostController.java — subscription resolvers
@SubscriptionMapping
public Flux<Book> bookCreated() {
    return bookSink.asFlux();   // all newly created books
}

@SubscriptionMapping
public Flux<Book> bookCreatedByAuthor(@Argument Long authorId) {
    return bookSink.asFlux()
            .filter(book -> book.getAuthor() != null
                    && book.getAuthor().getId().equals(authorId));
}

// BookController.java — emit on mutation
@MutationMapping
public Map<String, Object> createBook(@Argument CreateBookInput input) {
    Book book = bookService.create(input);
    bookSink.tryEmitNext(book);   // ← triggers all active subscriptions
    return Map.of("book", book, "errors", List.of());
}
```

**Subscription over WebSocket (GraphiQL test):**
```graphql
subscription {
  bookCreated {
    id
    title
    author { name }
  }
}
```

Spring for GraphQL uses the **graphql-ws** protocol (`graphql-transport-ws`) by default.
The WebSocket endpoint is `/graphql` (same path, different upgrade).

**Transport:** Requires `spring-boot-starter-websocket` on the classpath for subscription support.

---

### 5. `@BatchMapping` — N+1 Prevention

The classic N+1 problem: fetching a list of 50 books and calling `book.getAuthor()` for each
triggers 50 separate DB queries.

`@BatchMapping` collects all the "source" objects from a list query and resolves the field
for all of them in a single batch:

```java
@BatchMapping(typeName = "Book", field = "author")
public Map<Book, Author> author(List<Book> books) {
    // Called ONCE with all books from the current query result
    // Spring GraphQL collects all Book.author resolutions into this one call

    List<Long> authorIds = books.stream()
            .map(b -> b.getAuthor().getId())
            .distinct()
            .collect(Collectors.toList());

    // ONE query for all authors:
    List<Author> authors = authorRepository.findAllById(authorIds);
    Map<Long, Author> authorMap = authors.stream()
            .collect(Collectors.toMap(Author::getId, a -> a));

    // Return a Map<source, resolved> — Spring GraphQL maps each book to its author
    return books.stream()
            .collect(Collectors.toMap(b -> b, b -> authorMap.get(b.getAuthor().getId())));
}
```

**Without `@BatchMapping`** (N+1):
```
SELECT * FROM books                    -- 1 query
SELECT * FROM authors WHERE id = 1    -- query for book 1
SELECT * FROM authors WHERE id = 1    -- query for book 2 (same author, still N+1)
SELECT * FROM authors WHERE id = 2    -- query for book 3
... (50 queries for 50 books)
```

**With `@BatchMapping`** (1+1):
```
SELECT * FROM books                    -- 1 query
SELECT * FROM authors WHERE id IN (1, 2, 3)  -- 1 batch query
```

---

### 6. DataLoader via `BatchLoaderRegistry`

`DataLoader` is the standard GraphQL way to batch-load associated data. Spring GraphQL
provides `BatchLoaderRegistry` to register loaders:

```java
@Bean
public Object configureBatchLoaders(BatchLoaderRegistry registry,
                                    AuthorService authorService) {
    registry.forTypePair(Long.class, Author.class)
            .withName("authorLoader")
            .registerMappedBatchLoader((authorIds, env) -> {
                // Called once per request with ALL distinct authorIds
                List<Author> authors = authorService.findAllByIds(List.copyOf(authorIds));
                Map<Long, Author> authorMap = authors.stream()
                        .collect(Collectors.toMap(Author::getId, a -> a));
                return Mono.just(authorMap);  // returns Map<key, value>
            });
    return "configured";
}
```

**`@BatchMapping` vs `DataLoader`:**
- `@BatchMapping` — simpler Spring for GraphQL annotation; less boilerplate
- `DataLoader` via `BatchLoaderRegistry` — more control; supports `Mono`/`Flux`; reusable across controllers
- Both solve N+1; choose `@BatchMapping` for simple cases, `DataLoader` for complex/shared loaders

---

### 7. `@SchemaMapping` — Nested Field Resolvers

For fields that need custom resolution logic (not just accessing a property):

```java
// Resolves Author.books field — called when a query selects books on an author
@SchemaMapping(typeName = "Author", field = "books")
public List<Book> authorBooks(Author author) {
    return bookService.findByAuthorId(author.getId());
}

// Resolves Author.bookCount — computed field, not stored in DB
@SchemaMapping(typeName = "Author", field = "bookCount")
public int bookCount(Author author) {
    return bookService.countByAuthorId(author.getId());
}

// Resolves Post.author — @SchemaMapping for a specific type+field
@SchemaMapping(typeName = "Post", field = "author")
public Author postAuthor(Post post) {
    return post.getAuthor();
}
```

**When to use `@SchemaMapping` vs `@BatchMapping`:**
- `@SchemaMapping` — called **once per object**; fine for single objects, causes N+1 on lists
- `@BatchMapping` — called **once for the whole list**; required for list contexts to avoid N+1

For `Author.books` on a single author detail page → `@SchemaMapping` is fine.  
For `Book.author` when returning a list of 50 books → use `@BatchMapping`.

---

### 8. Cursor-Based Pagination (Connection Pattern)

The **Relay Connection** spec is the standard way to paginate in GraphQL:

```graphql
type BookConnection {
    edges: [BookEdge!]!          # list of wrapped nodes
    pageInfo: PageInfo!           # navigation metadata
    totalCount: Int!
}

type BookEdge {
    node: Book!                   # the actual book
    cursor: String!               # opaque cursor for this position
}

type PageInfo {
    hasNextPage: Boolean!
    hasPreviousPage: Boolean!
    startCursor: String
    endCursor: String
}
```

**Query with pagination + filter:**
```graphql
query {
  books(
    filter: { genre: FICTION, minRating: 4.0 }
    first: 10
    after: "cursor_from_previous_page"
  ) {
    totalCount
    edges {
      cursor
      node { id title rating author { name } }
    }
    pageInfo {
      hasNextPage
      endCursor     # use this as "after" in the next request
    }
  }
}
```

**Service implementation:**
```java
public BookConnection findAll(BookFilter filter, Integer first, String after) {
    // Decode cursor → offset
    int offset = after != null ? decodeCursor(after) : 0;
    int limit  = first  != null ? first : 20;

    List<Book> books = bookRepository.findWithFilter(filter, offset, limit + 1);
    boolean hasNext = books.size() > limit;
    if (hasNext) books = books.subList(0, limit);

    List<BookEdge> edges = IntStream.range(0, books.size())
            .mapToObj(i -> new BookEdge(books.get(i), encodeCursor(offset + i)))
            .collect(Collectors.toList());

    PageInfo pageInfo = new PageInfo(hasNext, offset > 0,
            edges.isEmpty() ? null : edges.get(0).cursor(),
            edges.isEmpty() ? null : edges.get(edges.size() - 1).cursor());

    return new BookConnection(edges, pageInfo, bookRepository.countWithFilter(filter));
}
```

---

### 9. Custom Scalars

GraphQL's built-in scalars: `String`, `Int`, `Float`, `Boolean`, `ID`.
For `Date`, `DateTime`, `UUID`, `JSON` — use `graphql-java-extended-scalars`:

```java
@Bean
public RuntimeWiringConfigurer runtimeWiringConfigurer() {
    return wiringBuilder -> wiringBuilder
            .scalar(ExtendedScalars.Date)        // java.time.LocalDate — format: "yyyy-MM-dd"
            .scalar(ExtendedScalars.DateTime)    // java.time.OffsetDateTime — ISO-8601
            .scalar(ExtendedScalars.GraphQLLong) // Long (GraphQL Int is 32-bit)
            .scalar(ExtendedScalars.Json);       // arbitrary JSON object
}
```

**Schema declaration:**
```graphql
scalar Date      # must match the name used in the scalar() registration
scalar DateTime
```

**Usage in schema:**
```graphql
type Book {
    publishedDate: Date     # serialized as "1937-09-21", deserialized as LocalDate
}
```

---

### 10. Exception Handling

`DataFetcherExceptionResolverAdapter` maps Java exceptions to typed GraphQL errors
with proper `errorType` codes:

```java
@Component
public class GraphQlExceptionHandler extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        if (ex instanceof NoSuchElementException) {
            return GraphqlErrorBuilder.newError(env)
                    .errorType(ErrorType.NOT_FOUND)
                    .message(ex.getMessage())
                    .build();
        }
        if (ex instanceof IllegalArgumentException || ex instanceof IllegalStateException) {
            return GraphqlErrorBuilder.newError(env)
                    .errorType(ErrorType.BAD_REQUEST)
                    .message(ex.getMessage())
                    .build();
        }
        // Never expose stack traces to clients
        return GraphqlErrorBuilder.newError(env)
                .errorType(ErrorType.INTERNAL_ERROR)
                .message("An unexpected error occurred")
                .build();
    }
}
```

**GraphQL error response:**
```json
{
  "data": { "book": null },
  "errors": [{
    "message": "Book not found: 999",
    "locations": [{"line": 2, "column": 3}],
    "path": ["book"],
    "extensions": { "classification": "NOT_FOUND" }
  }]
}
```

**Two error strategies:**
1. **Top-level GraphQL errors** (via `DataFetcherExceptionResolverAdapter`) — for system errors
   (DB down, invalid query, auth failure)
2. **Mutation payload errors** (`UserError` in the response body) — for domain/validation errors
   that the client should handle gracefully (not found, duplicate name, invalid state)

---

### 11. `@GraphQlTest` Slice Testing

`@GraphQlTest` loads only the GraphQL layer — schema, controllers, wiring — without JPA,
datasource, or the full Spring context. Services must be mocked.

```java
@GraphQlTest(BookController.class)
@Import({SubscriptionConfig.class, GraphQlConfig.class})
class BookControllerGraphQlTest {

    @Autowired
    private GraphQlTester graphQlTester;

    @MockBean
    private BookService bookService;

    @MockBean
    private AuthorService authorService;  // needed by GraphQlConfig DataLoader

    @Test
    void booksQuery_returnsBookConnection() {
        when(bookService.findAll(any(), any(), any()))
                .thenReturn(buildConnection(List.of(sampleBook())));

        graphQlTester.document("""
                {
                  books {
                    totalCount
                    edges {
                      cursor
                      node { id title genre rating }
                    }
                    pageInfo { hasNextPage }
                  }
                }
                """)
                .execute()
                .path("books.totalCount").entity(Integer.class).isEqualTo(1)
                .path("books.edges[0].node.title").entity(String.class).isEqualTo("The Hobbit")
                .path("books.pageInfo.hasNextPage").entity(Boolean.class).isEqualTo(false);
    }

    @Test
    void createBook_withInvalidAuthor_returnsUserError() {
        when(bookService.create(any()))
                .thenThrow(new NoSuchElementException("Author not found: 99"));

        graphQlTester.document("""
                mutation {
                  createBook(input: {
                    title: "Test", genre: FICTION, authorId: "99"
                  }) {
                    book { id }
                    errors { message code }
                  }
                }
                """)
                .execute()
                .path("createBook.errors[0].code").entity(String.class).isEqualTo("NOT_FOUND");
    }
}
```

**`GraphQlTester` path selectors:**
- `.path("books.edges[0].node.title")` — JSONPath-style navigation
- `.entity(String.class).isEqualTo("The Hobbit")` — type-safe assertion
- `.entityList(Book.class).hasSize(3)` — for list results
- `.errors().satisfy(errors -> ...)` — assert error list

---

## GraphQL API Reference

Access **GraphiQL IDE** at `http://localhost:8091/graphiql` — interactive query editor
with auto-complete, schema explorer, and query history.

### Sample Queries

**Get all books with author and pagination:**
```graphql
query GetBooks($genre: BookGenre, $first: Int, $after: String) {
  books(filter: { genre: $genre, minRating: 3.5 }, first: $first, after: $after) {
    totalCount
    edges {
      cursor
      node {
        id title genre rating publishedDate
        author { id name email }
      }
    }
    pageInfo { hasNextPage endCursor }
  }
}
```

**Get author with all their books:**
```graphql
query GetAuthor($id: ID!) {
  author(id: $id) {
    id name email bio
    bookCount
    books { id title genre rating }
    posts { id title status }
  }
}
```

### Sample Mutations

**Create a book:**
```graphql
mutation CreateBook($input: CreateBookInput!) {
  createBook(input: $input) {
    book {
      id title genre
      author { name }
    }
    errors { message code field }
  }
}
```
Variables:
```json
{
  "input": {
    "title": "Clean Code",
    "genre": "TECHNOLOGY",
    "authorId": "1",
    "publishedDate": "2008-08-01",
    "pages": 431,
    "rating": 4.5
  }
}
```

**Publish a post:**
```graphql
mutation PublishPost($id: ID!) {
  publishPost(id: $id) {
    post { id title status }
    errors { message code }
  }
}
```

### Subscriptions

```graphql
# Subscribe to all new books
subscription {
  bookCreated {
    id title genre
    author { name }
  }
}

# Subscribe to a specific author's new books
subscription {
  bookCreatedByAuthor(authorId: "1") {
    id title
  }
}
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Run

```bash
cd 14-spring-graphql-masterclass
./mvnw spring-boot:run
```

Application starts on `http://localhost:8091`.

### Explore the API

```bash
# Open GraphiQL IDE in browser
open http://localhost:8091/graphiql

# Raw HTTP query (no GraphiQL)
curl -X POST http://localhost:8091/graphql \
  -H "Content-Type: application/json" \
  -d '{"query":"{ authors { id name bookCount } }"}'

# View the full schema (introspection)
curl -X POST http://localhost:8091/graphql \
  -H "Content-Type: application/json" \
  -d '{"query":"{ __schema { types { name } } }"}'
```

---

## Running the Tests

```bash
# All tests
./mvnw test

# GraphQL slice tests only
./mvnw test -Dtest="BookControllerGraphQlTest,AuthorControllerGraphQlTest"
```

---

## Configuration Reference

```yaml
server:
  port: 8091

spring:
  graphql:
    graphiql:
      enabled: true         # GraphiQL IDE at /graphiql (disable in production)
    path: /graphql          # both HTTP and WebSocket endpoint
    schema:
      printer:
        enabled: true       # log the schema at startup (useful for debugging)
    websocket:
      path: /graphql        # subscriptions use the same path (different protocol)
```

### Key Configuration Properties

| Property | Default | Description |
|---|---|---|
| `spring.graphql.graphiql.enabled` | `false` | Enable interactive GraphiQL IDE |
| `spring.graphql.path` | `/graphql` | HTTP + WebSocket endpoint path |
| `spring.graphql.schema.locations` | `classpath:graphql/**/` | Where to find `.graphqls` files |
| `spring.graphql.schema.printer.enabled` | `false` | Log the merged schema at startup |

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Schema-first | `schema.graphqls` | Define the contract in SDL first; Java methods wire to it — frontend can start from schema before backend is done |
| `@QueryMapping` | `BookController.java` | Method name must match schema field name; `@Argument` deserializes GraphQL args to Java types |
| `@MutationMapping` | `BookController.java` | Same as `@QueryMapping` but for `Mutation` root type |
| Mutation payload pattern | `BookController.java` | Return `{data, errors[]}` — errors as data for domain failures vs top-level errors for system failures |
| `@BatchMapping` | `BookController.java` | Receives `List<Book>` for the whole result set; return `Map<Book, Author>` — Spring maps each book to its author in one batch |
| `DataLoader` | `GraphQlConfig.java` | `BatchLoaderRegistry` — more control than `@BatchMapping`; `Mono<Map<K,V>>` return; reusable across controllers |
| `@SchemaMapping` | `PostController.java` | Per-object resolver; fine for single objects; causes N+1 on lists — prefer `@BatchMapping` for list contexts |
| `@SubscriptionMapping` | `PostController.java` | Returns `Flux<T>` backed by `Sinks.Many` — Spring streams items over WebSocket as GraphQL subscription events |
| `Sinks.Many` for subscriptions | `SubscriptionConfig.java` | Shared `@Bean`; mutation emits via `tryEmitNext()`; subscription controller exposes as `asFlux()` |
| `scalar Date` | `GraphQlConfig.java` | Register via `RuntimeWiringConfigurer.scalar(ExtendedScalars.Date)`; must match scalar name in schema |
| `DataFetcherExceptionResolverAdapter` | `GraphQlExceptionHandler.java` | Maps Java exceptions to typed `ErrorType`; prevents stack traces from leaking to clients |
| `@GraphQlTest` | `BookControllerGraphQlTest.java` | Slice test — loads schema + controllers only; no JPA/datasource; fast and focused |
| `GraphQlTester.path()` | test classes | JSONPath-style navigation; `.entity(Class).isEqualTo()` for type-safe assertions |
| Connection pagination | `ConnectionDto.java` | `edges[].cursor` is the pagination token; `pageInfo.endCursor` → `after` in next request |
| Introspection | — | `{ __schema { types { name } } }` — clients discover the schema at runtime; disable in production if schema is private |
