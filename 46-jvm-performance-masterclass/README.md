# 46 — JVM Performance Masterclass

## What Is This Project?

A focused reference for **JVM internals, GC tuning, memory profiling, and performance analysis** — topics that appear in every senior Spring Boot interview. Covers GC algorithms, JVM flags, Java Flight Recorder, heap dump analysis, and memory leak patterns in Spring applications.

**Port:** `8118` | **Java:** 21 | **Spring Boot:** 3.2.3

---

## Topics to Cover

### 1. JVM Memory Areas

```
┌─────────────────────────────────────────────────────────┐
│                     JVM Process Memory                   │
│  ┌─────────────────┐  ┌──────────────┐  ┌────────────┐ │
│  │      Heap        │  │ Metaspace    │  │ Code Cache │ │
│  │  ┌───────────┐  │  │ (class meta) │  │  (JIT)     │ │
│  │  │   Young   │  │  └──────────────┘  └────────────┘ │
│  │  │  Eden+S0  │  │  ┌──────────────┐                  │
│  │  │   +S1     │  │  │ Thread Stack │ (per thread)     │
│  │  ├───────────┤  │  └──────────────┘                  │
│  │  │    Old    │  │  ┌──────────────┐                  │
│  │  │   (Tenured)│  │  │ Direct/Off- │                  │
│  │  └───────────┘  │  │ Heap Memory  │                  │
│  └─────────────────┘  └──────────────┘                  │
└─────────────────────────────────────────────────────────┘
```

Key interview points:
- **Eden** — new objects allocated here; most die young (minor GC)
- **Survivor S0/S1** — objects that survive GC are promoted, copying between S0/S1
- **Old/Tenured** — long-lived objects; major GC (Stop-The-World)
- **Metaspace** — class metadata (replaced PermGen in Java 8+); grows dynamically
- **Code Cache** — JIT-compiled native code; `ReservedCodeCacheSize`

---

### 2. Garbage Collectors Compared

| GC | Flag | Java | Use Case | Pause |
|----|------|------|----------|-------|
| **Serial** | `-XX:+UseSerialGC` | All | Single-core, small heap | High (STW) |
| **Parallel** | `-XX:+UseParallelGC` | All | Batch, throughput-focused | Medium (STW) |
| **G1GC** | `-XX:+UseG1GC` | 9+ (default since 9) | Balanced latency/throughput | Low-predictable |
| **ZGC** | `-XX:+UseZGC` | 15+ (production) | Sub-millisecond pauses, large heap | < 1 ms |
| **Shenandoah** | `-XX:+UseShenandoahGC` | 12+ (Red Hat) | Ultra-low latency | < 1 ms |

#### G1GC Deep Dive (Most Common in Production)
```
Heap divided into equal-sized regions (~2 MB each)
Young regions → mixed regions → old regions
G1 tracks "remembered sets" per region for cross-region references
Evacuation: copies live objects to empty regions (compacting)
Key properties:
  -XX:MaxGCPauseMillis=200  (soft goal — G1 adapts region count)
  -XX:G1HeapRegionSize=4m
  -XX:InitiatingHeapOccupancyPercent=45
```

#### ZGC Deep Dive (Java 21+)
- Concurrent: GC runs alongside application threads
- Coloured pointers (load barriers) — no stop-the-world for marking
- Handles terabyte-scale heaps
- Enable: `-XX:+UseZGC -XX:+ZGenerational` (Java 21 generational ZGC)

---

### 3. Key JVM Flags

```bash
# Heap sizing
-Xms512m                    # initial heap size (set = -Xmx to avoid resize pauses)
-Xmx2g                      # maximum heap size

# GC selection
-XX:+UseG1GC
-XX:MaxGCPauseMillis=200    # G1 pause goal

# GC logging (Java 9+)
-Xlog:gc*:file=/var/log/app/gc.log:time,uptime,level,tags:filecount=5,filesize=20m

# Metaspace
-XX:MetaspaceSize=256m      # initial metaspace (triggers GC when reached)
-XX:MaxMetaspaceSize=512m   # prevent unlimited growth

# Thread stack
-Xss512k                    # per-thread stack size (reduce for high thread counts)

# Crash dumps
-XX:+HeapDumpOnOutOfMemoryError
-XX:HeapDumpPath=/var/dumps/heap.hprof

# Diagnostics
-XX:+PrintFlagsFinal        # print all JVM flags at startup
-XX:+UnlockDiagnosticVMOptions
```

---

### 4. Java Flight Recorder (JFR)

Built-in, low-overhead profiler (< 1% overhead). Available in OpenJDK 11+.

```bash
# Start recording with JFR enabled
java -XX:+FlightRecorder \
     -XX:StartFlightRecording=duration=60s,filename=recording.jfr \
     -jar app.jar

# Or attach to running process
jcmd <pid> JFR.start duration=60s filename=recording.jfr
jcmd <pid> JFR.dump filename=recording.jfr
jcmd <pid> JFR.stop
```

Analyze in **JDK Mission Control** (JMC):
- CPU usage per method (hotspot methods)
- Memory allocation by class
- GC pause analysis
- Lock contention, thread blocking
- I/O wait times

Spring Boot 3 integration — expose JFR via Actuator custom endpoint.

---

### 5. Heap Dump Analysis

```bash
# Take heap dump of running process
jmap -dump:format=b,file=heap.hprof <pid>
# Or: kill -3 <pid> (triggers thread dump to stdout)

# Java 9+ equivalent
jcmd <pid> VM.heap_dump /tmp/heap.hprof
```

Analyze with **Eclipse Memory Analyzer (MAT)**:
1. Open `.hprof` file
2. Run "Leak Suspects Report"
3. Look for: retained heap, dominator tree, unreachable objects
4. `OQL` query: `SELECT * FROM java.util.HashMap WHERE size > 10000`

Common findings:
- Large `HashMap` in static fields (cache without eviction)
- `ThreadLocal` values not removed (HTTP thread pool reuse)
- `ClassLoader` leaks in hot-reload scenarios
- Hibernate session not closed, keeping entities reachable

---

### 6. Memory Leak Patterns in Spring

#### Static Collection Leak
```java
// LEAK: static map grows forever, never evicts
private static final Map<String, User> cache = new HashMap<>();

// FIX: use Caffeine/Guava cache with eviction, or Spring @Cacheable with TTL
```

#### ThreadLocal Leak (in thread pools)
```java
// LEAK: Tomcat worker threads are reused; ThreadLocal value survives requests
private static ThreadLocal<RequestContext> context = new ThreadLocal<>();

// FIX: always call remove() in a finally block or use interceptor
@Override public void afterCompletion(...) { context.remove(); }
```

#### `@Async` with Default Executor
```java
// Default SimpleAsyncTaskExecutor creates new Thread per task — not a pool
// Use ThreadPoolTaskExecutor with bounded queue instead
@Bean ThreadPoolTaskExecutor taskExecutor() {
    ThreadPoolTaskExecutor exec = new ThreadPoolTaskExecutor();
    exec.setCorePoolSize(5);
    exec.setMaxPoolSize(20);
    exec.setQueueCapacity(100);  // bounded queue prevents OOM
    return exec;
}
```

#### Hibernate N+1 + Large Result Set
```java
// Each lazy load fetches from DB; 10k entities = 10k queries + 10k objects in heap
// FIX: JOIN FETCH, entity graphs, projections (select only needed columns)
```

---

### 7. JIT Compilation

Tiered compilation (default):
- **Level 0** — interpreted (slow)
- **Level 1-3** — C1 compiler (client compiler, quick profiling)
- **Level 4** — C2 compiler (server compiler, aggressive optimization after profiling)

Key optimizations done by JIT:
- **Inlining** — replaces method call with method body at call site
- **Dead code elimination** — removes branches that never execute
- **Loop unrolling** — reduces loop overhead for short, predictable loops
- **Escape analysis** — object that doesn't escape method can be stack-allocated

Diagnose: `-XX:+PrintCompilation` — see which methods are JIT-compiled.

---

### 8. Micrometer + JVM Metrics

Spring Boot Actuator exposes built-in JVM metrics:
```
jvm.memory.used{area=heap}          — current heap usage
jvm.memory.max{area=heap}           — max heap
jvm.gc.pause                        — GC pause duration histogram
jvm.gc.memory.promoted              — bytes promoted to old gen per GC
jvm.threads.live                    — live thread count
jvm.threads.daemon                  — daemon threads
jvm.classes.loaded                  — loaded class count
jvm.buffer.memory.used{id=direct}   — off-heap direct buffer usage
```

Alert thresholds (common):
- Heap > 80% → warning; > 90% → critical
- GC pause > 500 ms → investigate
- Thread count > 200 for Tomcat → consider virtual threads (Java 21)

---

### 9. Virtual Threads (Java 21) — Performance Angle

```java
// Traditional: 1 platform thread per request → ~1 MB stack each → limits to ~1000 threads
// Virtual threads: millions of threads, parked when blocking I/O, mounted on carrier thread

// Enable in Spring Boot
server:
  tomcat:
    threads:
      virtual: true  # Spring Boot 3.2+
```

When NOT to use virtual threads:
- CPU-bound work — no benefit (carrier thread still occupied)
- `synchronized` blocks that pin carrier thread (use `ReentrantLock` instead)
- Profiling: virtual threads may not show up in JFR thread sampling

---

## Running the Project

```bash
cd 46-jvm-performance-masterclass
mvn spring-boot:run
# Metrics:  http://localhost:8118/actuator/metrics/jvm.memory.used
# Prometheus: http://localhost:8118/actuator/prometheus
# H2 console: http://localhost:8118/h2-console
```

### Useful JVM diagnostic commands
```bash
jps -l                          # list all JVM processes with main class
jstack <pid>                    # thread dump (detect deadlocks)
jmap -histo <pid> | head -30    # top 30 classes by object count
jstat -gc <pid> 1000            # GC stats every 1 second
jcmd <pid> VM.flags             # show all effective JVM flags
jcmd <pid> Thread.print         # thread dump (newer alternative to jstack)
```
