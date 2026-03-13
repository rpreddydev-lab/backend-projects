# 40 — Core Java Masterclass

## What Is This Project?

A comprehensive reference for **Core Java fundamentals** critical for cracking interviews at any level — covering Collections internals, Java 8–21 language features, OOP principles, SOLID, concurrency primitives, JVM fundamentals, and common interview coding patterns.

**Port:** `8112` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. Collections Internals
- `HashMap` — hash function, bucket array, linked-list → red-black tree at threshold 8, resizing/rehashing at load factor 0.75
- `LinkedHashMap` — insertion-order vs access-order, LRU cache implementation
- `TreeMap` — Red-Black tree, `Comparable` vs `Comparator`, `NavigableMap` operations
- `ConcurrentHashMap` — segment locking (Java 7) vs CAS + synchronized (Java 8+), `compute()`, `merge()`
- `ArrayList` vs `LinkedList` — time complexity trade-offs, when to use each
- `ArrayDeque` vs `LinkedList` as a queue — why `ArrayDeque` is preferred
- `PriorityQueue` — min-heap internals, custom comparator, `O(log n)` offer/poll
- `equals()` / `hashCode()` contract — why breaking it silently corrupts `HashMap`

### 2. Java 8 Features
- Lambda expressions and functional interfaces (`Predicate`, `Function`, `Supplier`, `Consumer`, `BiFunction`)
- Method references — static, instance, constructor
- `Stream` API — `map`, `filter`, `reduce`, `collect`, `flatMap`, `distinct`, `sorted`, `limit`, `skip`
- Terminal collectors — `groupingBy`, `partitioningBy`, `toMap`, `joining`, `counting`, `summarizingInt`
- `Optional` — `map()`, `flatMap()`, `orElse()` vs `orElseGet()` (lazy evaluation trap), `filter()`, `ifPresent()`
- `CompletableFuture` — `thenApply`, `thenCompose`, `thenCombine`, `allOf`, `anyOf`, exception handling with `exceptionally`
- Default and static interface methods

### 3. Java 9–21 Features
- `var` (local type inference, Java 10)
- `record` classes — immutability, compact constructors, custom accessor methods (Java 14+)
- `sealed` classes and `permits` — exhaustive pattern matching (Java 17+)
- `switch` expressions — arrow syntax, `yield`, exhaustiveness (Java 14+)
- Pattern matching `instanceof` — `if (obj instanceof String s)` (Java 16+)
- Text blocks — `"""..."""`, indentation stripping (Java 15+)
- `SequencedCollection` — `getFirst()`, `getLast()`, `reversed()` (Java 21)
- `StructuredTaskScope` — `invokeAll` / `invokeAny` patterns (Java 21 preview)

### 4. OOP Principles & SOLID
- Single Responsibility Principle — one reason to change
- Open/Closed Principle — open for extension, closed for modification (Strategy pattern)
- Liskov Substitution Principle — subtypes must be substitutable
- Interface Segregation Principle — many small interfaces over one fat interface
- Dependency Inversion Principle — depend on abstractions, not concretions
- Composition vs inheritance — when each is appropriate
- Abstract class vs interface — post Java 8 trade-offs
- Cohesion vs coupling definitions with examples

### 5. Concurrency Primitives
- `synchronized` — monitor lock, intrinsic lock, reentrant behaviour
- `volatile` — visibility guarantee, happens-before, why it doesn't ensure atomicity
- `ReentrantLock` vs `synchronized` — `tryLock()`, `lockInterruptibly()`, fairness
- `AtomicInteger`, `AtomicLong`, `AtomicReference` — CAS (Compare-And-Swap) internals
- `CountDownLatch` vs `CyclicBarrier` vs `Phaser` — when to use each
- `ExecutorService` — `ThreadPoolExecutor` parameters (`corePoolSize`, `maxPoolSize`, `keepAliveTime`, `workQueue`, `rejectedExecutionHandler`)
- `Future` vs `CompletableFuture` — blocking vs non-blocking result retrieval
- Deadlock — conditions, detection, prevention
- Thread-safe class design — immutability, confinement, synchronisation

### 6. JVM Fundamentals
- JVM memory areas — Heap (Young/Old gen), Stack, Method Area / Metaspace, PC register
- GC algorithms — Serial, Parallel, G1GC (default), ZGC, Shenandoah — trade-offs
- GC tuning flags — `-Xms`, `-Xmx`, `-XX:+UseG1GC`, `-XX:MaxGCPauseMillis`
- Strong vs Soft vs Weak vs Phantom references
- Class loading — Bootstrap → Extension → Application classloader, delegation model
- JIT compilation — interpreted → C1 → C2, method inlining, escape analysis
- `String` pool — interning, `String.intern()`, why `==` vs `equals()` matters

### 7. Exception Handling
- Checked vs unchecked exceptions — when to use each
- `try-with-resources` — `AutoCloseable`, suppressed exceptions
- Exception chaining — `new RuntimeException("msg", cause)`
- Custom exceptions — business exceptions extending `RuntimeException`
- `finally` block — when it does NOT execute

### 8. Design Patterns (GOF)
- **Creational** — Singleton (double-checked locking, enum), Builder, Factory Method, Abstract Factory, Prototype
- **Structural** — Adapter, Decorator, Facade, Proxy (JDK dynamic vs CGLIB), Composite, Bridge
- **Behavioral** — Strategy, Template Method, Observer, Chain of Responsibility, Command, Iterator, State
- Spring examples of each pattern — `JdbcTemplate` (Template Method), `@Transactional` (Proxy), `ApplicationEventPublisher` (Observer)

### 9. Common Interview Coding Patterns
- Two pointers, sliding window, fast/slow pointers
- HashMap for frequency counting, anagram detection
- Stack for balanced parentheses, monotonic stack
- Binary search on sorted arrays
- Tree traversals — inorder, preorder, postorder (recursive + iterative)
- BFS/DFS on graphs
- Dynamic programming — memoization vs tabulation, classic problems

---

## Running the Project

```bash
cd 40-core-java-masterclass
mvn spring-boot:run
# H2 console: http://localhost:8112/h2-console
```
