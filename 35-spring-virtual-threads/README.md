# 35 — Spring Virtual Threads

> **Java 21 Project Loom** — `spring.threads.virtual.enabled=true`, `Executors.newVirtualThreadPerTaskExecutor()`, `@Async` on virtual threads, carrier-thread pinning pitfalls, `ThreadLocal` propagation, and side-by-side performance comparison.

---

## What & Why

| Aspect | Detail |
|--------|--------|
| **Spring Boot** | 3.2.3 |
| **Java** | 21 (Project Loom — virtual threads GA) |
| **Server port** | 8107 |
| **Database** | H2 in-memory (`vtdb`) |
| **Key feature** | `spring.threads.virtual.enabled=true` → Tomcat uses virtual threads for every request |
| **Why it matters** | Virtual threads eliminate the classic "thread-per-request" scalability ceiling — 10,000+ concurrent tasks with minimal OS-thread overhead |

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Project Structure](#project-structure)
3. [Virtual Threads vs Platform Threads](#virtual-threads-vs-platform-threads)
4. [Spring Boot Auto-Configuration](#spring-boot-auto-configuration)
5. [VirtualThreadConfig — @Async & @Scheduled Executors](#virtualthreadconfig--async--scheduled-executors)
6. [ConcurrencyDemoService — Fan-Out Patterns](#concurrencyDemoservice--fan-out-patterns)
7. [StructuredConcurrencyService — invokeAll / invokeAny](#structuredconcurrencyservice--invokeall--invokeany)
8. [PinningDemoService — Carrier-Thread Pinning](#pinningdemoservice--carrier-thread-pinning)
9. [AsyncDemoService — @Async on Virtual Threads](#asyncdemoservice--async-on-virtual-threads)
10. [API Reference](#api-reference)
11. [Running the Application](#running-the-application)
12. [Key Learning Points](#key-learning-points)

---

## Architecture Overview

```
┌────────────────────────────────────────────────────────────────────────┐
│                  Java 21 Virtual Thread Model                           │
│                                                                         │
│  OS Threads (carrier threads, ≈ #CPU cores)                            │
│  ┌──────┐  ┌──────┐  ┌──────┐  ┌──────┐                               │
│  │  CT1  │  │  CT2  │  │  CT3  │  │  CT4  │   (few, expensive)        │
│  └──┬───┘  └──┬───┘  └──┬───┘  └──┬───┘                               │
│     │  mount  │  mount  │  mount  │  mount                             │
│  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐  ┌──▼──┐  ┌──────┐ ┌──────┐ ┌──────┐     │
│  │ VT1  │  │ VT2  │  │ VT3  │  │ VT4  │  │ VT5  │ │ VT6  │ │ ...  │  │
│  └─────┘  └─────┘  └─────┘  └─────┘  └─── blocking → parked ────┘    │
│                   (millions possible, ~1 KB stack each)                 │
└────────────────────────────────────────────────────────────────────────┘

Spring Boot Request Handling (spring.threads.virtual.enabled=true):
┌────────────────────────────────────────────────────────────────────────┐
│  Client Request                                                         │
│       │                                                                 │
│       ▼                                                                 │
│  Tomcat accepts connection → creates Virtual Thread for each request   │
│  (instead of borrowing from fixed platform thread pool)                │
│       │                                                                 │
│       ├─── @RestController.handleRequest()                              │
│       │         └─── blocks on DB/HTTP → VT parks, carrier freed       │
│       │                                                                 │
│  @Async methods ──────▶ SimpleAsyncTaskExecutor(virtualThreads=true)   │
│  @Scheduled tasks ────▶ SimpleAsyncTaskScheduler(virtualThreads=true)  │
└────────────────────────────────────────────────────────────────────────┘
```

---

## Project Structure

```
35-spring-virtual-threads/
├── pom.xml
└── src/main/java/com/virtualthreads/
    ├── SpringVirtualThreadsApplication.java
    ├── config/
    │   └── VirtualThreadConfig.java              # @Async/@Scheduled virtual thread executors
    ├── api/
    │   ├── ConcurrencyController.java            # Fan-out, async, pinning, thread-info endpoints
    │   ├── TaskController.java                   # CRUD task endpoints
    │   └── GlobalExceptionHandler.java
    ├── domain/
    │   └── Task.java                             # @Entity for task persistence demo
    ├── repository/
    │   └── TaskRepository.java
    ├── service/
    │   ├── ConcurrencyDemoService.java           # fanOutVirtualThreads vs fanOutPlatformThreads
    │   ├── StructuredConcurrencyService.java     # invokeAll (all-or-nothing), invokeAny (hedged)
    │   ├── PinningDemoService.java               # synchronized (bad) vs ReentrantLock (good)
    │   ├── AsyncDemoService.java                 # @Async returning CompletableFuture
    │   ├── ScheduledVirtualThreadService.java    # @Scheduled tasks on virtual threads
    │   └── TaskService.java
    └── resources/
        └── application.yml                       # spring.threads.virtual.enabled=true
```

---

## Virtual Threads vs Platform Threads

| Property | Platform Thread | Virtual Thread |
|---------|----------------|----------------|
| Backed by | OS thread (1:1 mapping) | JDK scheduler (M:N mapping to carrier threads) |
| Creation cost | ~1 ms, ~1 MB stack | ~1 µs, ~few KB |
| Max practical count | ~10,000 | Millions |
| Blocking behavior | Blocks OS thread | Parks VT, carrier thread freed |
| CPU-bound work | Optimal | Same — limited by CPU cores |
| I/O-bound work | Context-switch overhead | Ideal — park/unmount on every block |
| `ThreadLocal` | Works normally | Works — per-VT copy, but avoid heavy values |
| `synchronized` | Works | ⚠️ May pin carrier thread if blocking |
| `ReentrantLock` | Works | ✅ Always parks VT safely |

---

## Spring Boot Auto-Configuration

### Single YAML Property

```yaml
spring:
  threads:
    virtual:
      enabled: true   # Spring Boot 3.2+ feature
```

This one property tells Spring Boot to:
1. Configure Tomcat's `TomcatVirtualThreadsProtocolHandlerCustomizer` — each HTTP request runs on a new virtual thread instead of a pooled platform thread
2. Configure the default `applicationTaskExecutor` to use virtual threads

### What Changes with `enabled: true`

| Component | Without VT | With `spring.threads.virtual.enabled=true` |
|-----------|-----------|------------------------------------------|
| Tomcat request handling | Fixed thread pool (200 threads) | Virtual thread per request |
| Spring `@Async` default executor | `ThreadPoolTaskExecutor` | `SimpleAsyncTaskExecutor(virtualThreads=true)` |
| `@Scheduled` scheduler | `ThreadPoolTaskScheduler` | `SimpleAsyncTaskScheduler(virtualThreads=true)` |

---

## VirtualThreadConfig — @Async & @Scheduled Executors

```java
@Configuration
@EnableAsync
@EnableScheduling
public class VirtualThreadConfig {

    /**
     * @Async executor backed by virtual threads.
     * SimpleAsyncTaskExecutor creates a new thread per task — cheap with VTs.
     */
    @Primary
    @Bean(name = {"virtualThreadExecutor", "taskExecutor"})
    public AsyncTaskExecutor virtualThreadExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("vt-async-");
        executor.setVirtualThreads(true);   // Java 21: threads are virtual
        return executor;
    }

    /**
     * Spring 6.1's SimpleAsyncTaskScheduler — designed for virtual thread pairing.
     * Replaces ThreadPoolTaskScheduler for @Scheduled methods.
     */
    @Bean
    public SimpleAsyncTaskScheduler taskScheduler() {
        SimpleAsyncTaskScheduler scheduler = new SimpleAsyncTaskScheduler();
        scheduler.setVirtualThreads(true);
        scheduler.setThreadNamePrefix("vt-sched-");
        return scheduler;
    }
}
```

### Executor Comparison

| Executor Class | Platform Threads | Virtual Threads |
|----------------|-----------------|-----------------|
| `ThreadPoolTaskExecutor` | ✅ Fixed pool, queue | ❌ Not VT-native |
| `SimpleAsyncTaskExecutor` | ✅ New thread per task | ✅ `.setVirtualThreads(true)` |
| `SimpleAsyncTaskScheduler` | ✅ | ✅ `.setVirtualThreads(true)` — Spring 6.1+ |
| `Executors.newVirtualThreadPerTaskExecutor()` | ❌ | ✅ Pure Java, try-with-resources |

---

## ConcurrencyDemoService — Fan-Out Patterns

```java
// ── Pattern: Fan-out with virtual threads ────────────────────────────────
public long fanOutVirtualThreads(int count, int delayMs) throws InterruptedException {
    long start = System.currentTimeMillis();

    try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
        // Each task gets its own virtual thread — no pool size limit
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            futures.add(exec.submit(() -> {
                Thread.sleep(delayMs);      // parks VT, carrier is freed
                return null;
            }));
        }
        for (Future<?> f : futures) f.get();
    }
    return System.currentTimeMillis() - start;
}

// ── Pattern: Fan-out with platform threads (for comparison) ─────────────
public long fanOutPlatformThreads(int count, int delayMs) throws InterruptedException {
    long start = System.currentTimeMillis();
    int poolSize = Math.min(count, 200);    // bounded pool — queuing occurs above 200

    try (ExecutorService pool = Executors.newFixedThreadPool(poolSize)) {
        // Tasks beyond poolSize queue and wait for a free thread
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            futures.add(pool.submit(() -> {
                Thread.sleep(delayMs);      // blocks OS thread
                return null;
            }));
        }
        for (Future<?> f : futures) f.get();
    }
    return System.currentTimeMillis() - start;
}
```

### Expected Performance Results

For `count=500`, `delayMs=50`:

| Strategy | Expected Time | Why |
|---------|--------------|-----|
| Virtual threads | ~55 ms | All 500 tasks run truly concurrently |
| Platform threads (pool=200) | ~150 ms | 3 batches: 200 + 200 + 100 |

---

## StructuredConcurrencyService — invokeAll / invokeAny

Simulates **Structured Concurrency** patterns using stable Java 21 APIs (no `--enable-preview` required):

```java
// ── Pattern 1: invokeAll — all-or-nothing ────────────────────────────────
// Use case: fetch user profile AND account balance in parallel — need both
public AggregateResult fetchBoth(Callable<String> primary,
                                  Callable<String> secondary) throws Exception {
    try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
        List<Future<String>> futures = exec.invokeAll(List.of(primary, secondary));
        String p = futures.get(0).get();    // re-throws if task threw
        String s = futures.get(1).get();
        return new AggregateResult(p, s, elapsedMs);
    }
    // try-with-resources: executor closed → all tasks guaranteed to finish
}

// ── Pattern 2: invokeAny — hedged request / first-wins ───────────────────
// Use case: call primary API, hedge with fallback, use whichever responds first
public String hedgedFetch(Callable<String> primary,
                           Callable<String> fallback) throws Exception {
    try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
        return exec.invokeAny(List.of(primary, fallback));
        // Winner's result returned; loser is automatically cancelled
    }
}

// ── Pattern 3: invokeAll with timeout — deadline-bounded ─────────────────
public <T> T withTimeout(Callable<T> task, long timeoutMs) throws Exception {
    try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
        List<Future<T>> futures = exec.invokeAll(
            List.of(task), timeoutMs, TimeUnit.MILLISECONDS);
        Future<T> f = futures.get(0);
        if (f.isCancelled()) throw new TimeoutException("Task exceeded " + timeoutMs + " ms");
        return f.get();
    }
}
```

### Result Record

```java
// Java 16+ record — immutable, auto-generates equals/hashCode/toString
public record AggregateResult(String primary, String secondary, long durationMs) {}
```

---

## PinningDemoService — Carrier-Thread Pinning

### What Is Pinning?

When a virtual thread holds a `synchronized` lock and **blocks** (e.g., calls `Thread.sleep()`), the JDK **cannot unmount** it from the carrier platform thread. The carrier is "pinned" and unavailable for other virtual threads.

```
Without pinning (ReentrantLock):
  VT1 acquires lock → blocks → parks → carrier is freed → VT2 mounts on carrier

With pinning (synchronized):
  VT1 acquires sync block → blocks → CARRIER IS PINNED → VT2 must wait for another carrier
```

### Anti-Pattern: `synchronized`

```java
// ⚠️ BAD: synchronized with blocking inside causes carrier pinning
public synchronized long addPinned(long value) {
    pinnedSum += value;
    Thread.sleep(1);   // blocks while holding the synchronized lock → pins carrier
    return pinnedSum;
}
```

### Solution: `ReentrantLock`

```java
private final ReentrantLock safeLock = new ReentrantLock();

// ✅ GOOD: ReentrantLock allows VT to park without pinning the carrier
public long addSafe(long value) {
    safeLock.lock();
    try {
        safeSum += value;
        Thread.sleep(1);   // VT parks, carrier is released
        return safeSum;
    } finally {
        safeLock.unlock();
    }
}
```

### ThreadLocal with Virtual Threads

```java
private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

public String runWithRequestId(String requestId, Callable<String> task) throws Exception {
    REQUEST_ID.set(requestId);       // Each VT gets its own copy
    try {
        return task.call();
    } finally {
        REQUEST_ID.remove();         // ⚠️ Always clear — prevents memory leaks
    }
}
```

> **Note:** Java 21 Preview introduces `ScopedValue` as the VT-optimized alternative to `ThreadLocal`. `ThreadLocal` works correctly with VTs but creates one copy per VT — avoid heavy objects.

---

## AsyncDemoService — @Async on Virtual Threads

```java
@Service
public class AsyncDemoService {

    // Runs on a fresh virtual thread (via VirtualThreadConfig.virtualThreadExecutor)
    @Async
    public CompletableFuture<String> asyncTask(String taskName, long delayMs) {
        Thread t = Thread.currentThread();
        log.info("[{}] starting on thread={} virtual={}", taskName, t.getName(), t.isVirtual());
        // "virtual=true" — confirms this runs on a virtual thread

        TimeUnit.MILLISECONDS.sleep(delayMs);   // parks VT, doesn't block a carrier

        return CompletableFuture.completedFuture(
            "Task '%s' completed on thread=%s (virtual=%s)"
                .formatted(taskName, t.getName(), t.isVirtual()));
    }

    // Fire N tasks in parallel — each gets its own VT
    @Async
    public CompletableFuture<List<String>> parallelFetch(List<String> items, long delayMs) {
        List<CompletableFuture<String>> futures = items.stream()
            .map(item -> asyncTask(item, delayMs))
            .toList();

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
            .thenApply(v -> futures.stream().map(CompletableFuture::join).toList());
    }
}
```

---

## API Reference

### Concurrency Demos

| Method | URL | Description |
|--------|-----|-------------|
| `GET` | `/api/concurrency/thread-info` | Current thread name, ID, isVirtual |
| `GET` | `/api/concurrency/virtual?count=100&delayMs=20` | Fan-out on virtual threads — wall clock time |
| `GET` | `/api/concurrency/platform?count=100&delayMs=20` | Fan-out on platform threads — wall clock time |
| `GET` | `/api/concurrency/async?count=10&delayMs=50` | Fire N `@Async` tasks, collect results |
| `GET` | `/api/concurrency/lock/safe?value=5` | Increment counter with `ReentrantLock` |
| `GET` | `/api/concurrency/lock/pinned?value=5` | Increment with `synchronized` (pinning demo) |
| `POST` | `/api/concurrency/lock/reset` | Reset pinning demo counters |
| `GET` | `/api/concurrency/thread-local?requestId=abc` | ThreadLocal propagation demo |

### Tasks CRUD

| Method | URL | Description |
|--------|-----|-------------|
| `GET` | `/api/tasks` | List all tasks |
| `POST` | `/api/tasks` | Create a task |
| `GET` | `/api/tasks/{id}` | Get task by ID |
| `DELETE` | `/api/tasks/{id}` | Delete task |

### cURL Examples

```bash
# Check if request handler is virtual thread
curl -s http://localhost:8107/api/concurrency/thread-info | jq .
# → {"name":"vt-1","virtual":true,"id":23,"daemon":true}

# Compare: 500 tasks, 30ms each — virtual threads (all run concurrently)
curl -s "http://localhost:8107/api/concurrency/virtual?count=500&delayMs=30" | jq .
# → {"threadType":"virtual","taskCount":500,"delayMs":30,"elapsedMs":45}

# Compare: same 500 tasks — platform threads (pool=200, queues 300)
curl -s "http://localhost:8107/api/concurrency/platform?count=500&delayMs=30" | jq .
# → {"threadType":"platform","taskCount":500,"delayMs":30,"elapsedMs":94}

# @Async on virtual threads
curl -s "http://localhost:8107/api/concurrency/async?count=20&delayMs=100" | jq .

# ReentrantLock — safe (no carrier pinning)
curl -s "http://localhost:8107/api/concurrency/lock/safe?value=10" | jq .
# → {"strategy":"ReentrantLock (no pinning)","sum":10}

# Synchronized — potential carrier pinning
curl -s "http://localhost:8107/api/concurrency/lock/pinned?value=10" | jq .
# → {"strategy":"synchronized (may pin carrier)","sum":10}

# ThreadLocal propagation
curl -s "http://localhost:8107/api/concurrency/thread-local?requestId=req-42" | jq .
# → {"requestId":"req-42","virtualThread":true,...}
```

---

## Running the Application

```bash
cd 35-spring-virtual-threads
mvn spring-boot:run
```

To verify virtual threads are active, look for this in startup logs:
```
Tomcat started on port(s): 8107 (http) with context path ''
```
Then call `/api/concurrency/thread-info` — `"virtual": true` confirms Tomcat request threads are virtual.

---

## Key Learning Points

| # | Concept | Takeaway |
|---|---------|----------|
| 1 | **`spring.threads.virtual.enabled=true`** | Single YAML flag that switches Tomcat and Spring async/scheduled infrastructure to virtual threads |
| 2 | **Virtual thread creation cost** | ~1 µs vs ~1 ms for platform threads — creates millions without exhausting OS |
| 3 | **Blocking is cheap in VTs** | `Thread.sleep()`, JDBC, HTTP blocking — all park the VT and free the carrier; no OS thread wasted |
| 4 | **`Executors.newVirtualThreadPerTaskExecutor()`** | New executor per scoped block; use with try-with-resources — tasks guaranteed to finish before scope exits |
| 5 | **`synchronized` pinning** | If VT blocks while holding `synchronized`, carrier thread is pinned — use `ReentrantLock` instead |
| 6 | **`ReentrantLock` — VT-safe locking** | Blocking on `ReentrantLock` parks the VT safely; carrier is released for other VTs |
| 7 | **`ThreadLocal` with VTs** | Works correctly — each VT gets its own copy; always call `remove()` after task to prevent leaks |
| 8 | **`SimpleAsyncTaskExecutor.setVirtualThreads(true)`** | Makes `@Async` methods run on virtual threads — no thread pool configuration needed |
| 9 | **`SimpleAsyncTaskScheduler`** | Spring 6.1 scheduler designed for VT pairing — replaces `ThreadPoolTaskScheduler` |
| 10 | **`invokeAll` — all-or-nothing** | Fan-out pattern: all tasks run concurrently, first failure propagates, all cancelled |
| 11 | **`invokeAny` — hedged requests** | Race pattern: first successful result returned, losers cancelled — reduces tail latency |
| 12 | **`invokeAll` with timeout** | Deadline-bounded execution — cancelled `Future.isCancelled()` signals timeout exceeded |
| 13 | **CPU-bound work** | Virtual threads do NOT help CPU-bound tasks — still limited by carrier thread count (≈ #cores) |
| 14 | **`Thread.isVirtual()`** | Runtime check added in Java 21 — useful in tests and logging to confirm VT execution |
