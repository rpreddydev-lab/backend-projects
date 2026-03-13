package com.corejava.controller;

import com.corejava.collections.HashMapInternalsDemo;
import com.corejava.java8.Java8FeaturesDemo;
import com.corejava.java21.Java21FeaturesDemo;
import com.corejava.concurrency.ConcurrencyPrimitivesDemo;
import com.corejava.jvm.JvmInternalsDemo;
import com.corejava.exceptions.ExceptionHandlingDemo;
import com.corejava.patterns.DesignPatternsDemo;
import com.corejava.solid.SolidPrinciplesDemo;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * REST Controller to run and observe all Core Java demos via HTTP.
 *
 * GET /api/demo/{topic}
 *   topics: collections, java8, java21, solid, concurrency, jvm, exceptions, patterns
 *
 * GET /api/demo/all   — runs all demos and returns a summary
 */
@RestController
@RequestMapping("/api/demo")
public class CoreJavaDemoController {

    private final HashMapInternalsDemo collectionsDemo  = new HashMapInternalsDemo();
    private final Java8FeaturesDemo    java8Demo        = new Java8FeaturesDemo();
    private final Java21FeaturesDemo   java21Demo       = new Java21FeaturesDemo();
    private final ConcurrencyPrimitivesDemo concurrency = new ConcurrencyPrimitivesDemo();
    private final JvmInternalsDemo     jvmDemo          = new JvmInternalsDemo();
    private final ExceptionHandlingDemo exDemo          = new ExceptionHandlingDemo();
    private final DesignPatternsDemo   patternsDemo     = new DesignPatternsDemo();

    // -----------------------------------------------------------------------
    // Collections
    // -----------------------------------------------------------------------
    @GetMapping("/collections")
    public ResponseEntity<Map<String, Object>> collectionsDemo() {
        Map<String, Object> result = new LinkedHashMap<>();

        result.put("topic", "Collections Internals");
        result.put("basicMap", collectionsDemo.basicHashMapBehaviour());
        result.put("equalsHashCodeContract", collectionsDemo.equalsHashCodeContract());

        var lru = collectionsDemo.lruCacheWithLinkedHashMap(3);
        lru.put(1, "one"); lru.put(2, "two"); lru.put(3, "three");
        lru.get(1);        // access key 1 — moves to most-recently-used
        lru.put(4, "four"); // evicts LRU → key 2 is evicted
        result.put("lruCache_afterEviction", lru);

        result.put("keyPoints", List.of(
            "HashMap default capacity=16, loadFactor=0.75, resizes at 12 entries",
            "Bucket collisions: linked list → red-black tree at threshold 8",
            "equals() + hashCode() MUST be consistent — violation silently corrupts HashMap",
            "LinkedHashMap(true) = access-order → basis for O(1) LRU cache",
            "ConcurrentHashMap uses CAS for empty bins, synchronized on bin head for collisions",
            "PriorityQueue is a min-heap: offer/poll O(log n), peek O(1)"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // Java 8
    // -----------------------------------------------------------------------
    @GetMapping("/java8")
    public ResponseEntity<Map<String, Object>> java8Demo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "Java 8 Features");

        // Demonstrate stream collectors
        List<String> names = List.of("Alice", "Bob", "Charlie", "Dave", "Eve", "Alice");
        result.put("groupByLength",
            names.stream().collect(java.util.stream.Collectors.groupingBy(String::length)));
        result.put("countByLength",
            names.stream().collect(java.util.stream.Collectors.groupingBy(String::length, java.util.stream.Collectors.counting())));
        result.put("joined",
            names.stream().distinct().collect(java.util.stream.Collectors.joining(", ", "[", "]")));
        result.put("flatMapExample",
            List.of(List.of(1,2), List.of(3,4), List.of(5)).stream()
                .flatMap(Collection::stream).toList());

        // Optional chain
        Optional<String> opt = Optional.of("  hello world  ");
        result.put("optionalChain",
            opt.map(String::trim)
               .filter(s -> s.length() > 5)
               .map(String::toUpperCase)
               .orElse("EMPTY"));

        result.put("keyPoints", List.of(
            "Stream operations are LAZY — intermediate ops execute only when terminal op is called",
            "orElse() ALWAYS evaluates default; orElseGet() is LAZY (use for expensive computations)",
            "flatMap flattens a Stream<Stream<T>> into Stream<T>",
            "CompletableFuture.thenCompose = flatMap; thenApply = map",
            "Method reference :: is syntactic sugar for a lambda"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // Java 9–21
    // -----------------------------------------------------------------------
    @GetMapping("/java21")
    public ResponseEntity<Map<String, Object>> java21Demo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "Java 9–21 Features");

        // record demo
        Java21FeaturesDemo.Person person = new Java21FeaturesDemo.Person("Alice", 30);
        result.put("record_person", Map.of(
            "name", person.name(),
            "age", person.age(),
            "isAdult", person.isAdult(),
            "toString", person.toString()
        ));

        // switch expression + sealed types
        Java21FeaturesDemo demo = new Java21FeaturesDemo();
        Java21FeaturesDemo.Shape circle    = new Java21FeaturesDemo.Circle(5.0);
        Java21FeaturesDemo.Shape rectangle = new Java21FeaturesDemo.Rectangle(4.0, 3.0);
        result.put("sealedShape_circleArea",    demo.calculateArea(circle));
        result.put("sealedShape_rectangleArea", demo.calculateArea(rectangle));

        result.put("switchClassify_0",  demo.classify(0));
        result.put("switchClassify_2",  demo.classify(2));
        result.put("switchClassify_99", demo.classify(99));

        result.put("keyPoints", List.of(
            "record is immutable; generates equals, hashCode, toString, accessors automatically",
            "sealed class restricts which classes can extend/implement it — enables exhaustive switch",
            "switch expression (arrow syntax) returns a value and requires exhaustiveness",
            "Pattern matching instanceof: if (obj instanceof String s) — no redundant cast",
            "Text blocks strip common leading whitespace (position of closing \"\"\" sets indent)",
            "var is compile-time type inference — identical bytecode to explicit type"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // SOLID
    // -----------------------------------------------------------------------
    @GetMapping("/solid")
    public ResponseEntity<Map<String, Object>> solidDemo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "SOLID Principles");
        result.put("principles", Map.of(
            "S_SingleResponsibility",
                "One class, one reason to change. OrderService orders; EmailService emails.",
            "O_OpenClosed",
                "Open for extension, closed for modification. Add TriangleShape without editing AreaCalculator.",
            "L_LiskovSubstitution",
                "Subtypes substitutable for base type. Penguin must NOT extend FlyingBird.",
            "I_InterfaceSeg",
                "Many small interfaces. SimplePrinter only implements Printable, not Faxable.",
            "D_DependencyInversion",
                "Depend on abstractions. OrderService injects OrderRepository interface, not MySqlRepo."
        ));
        result.put("springExamples", Map.of(
            "S", "Separate @Service for each concern",
            "O", "Strategy pattern with @Qualifier/@Autowired",
            "L", "Any JpaRepository impl can replace another",
            "I", "Use CrudRepository not JpaRepository if only findById needed",
            "D", "Constructor injection of interfaces, not concrete classes"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // Concurrency
    // -----------------------------------------------------------------------
    @GetMapping("/concurrency")
    public ResponseEntity<Map<String, Object>> concurrencyDemo() throws InterruptedException {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "Concurrency Primitives");

        // Demonstrate AtomicInteger
        java.util.concurrent.atomic.AtomicInteger counter = new java.util.concurrent.atomic.AtomicInteger(0);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            threads.add(Thread.ofVirtual().start(counter::incrementAndGet));
        }
        for (Thread t : threads) t.join();
        result.put("atomicCounter_after_100_increments", counter.get()); // always 100

        result.put("keyPoints", List.of(
            "volatile guarantees VISIBILITY but NOT atomicity (i++ is 3 operations)",
            "synchronized guarantees both VISIBILITY and ATOMICITY",
            "ReentrantLock: tryLock(timeout) prevents deadlock; always unlock in finally",
            "AtomicInteger uses CAS (hardware instruction) — no locks needed",
            "CountDownLatch: one-shot, can't be reset. CyclicBarrier: reusable",
            "ThreadPoolExecutor: tasks go to queue when core pool full; new threads when queue full",
            "Deadlock: prevent by acquiring locks in consistent global order"
        ));

        result.put("executorFlowDescription",
            "1.active<core: new thread  2.active>=core: enqueue  3.queue full+active<max: new thread  4.queue full+active=max: rejection policy");

        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // JVM
    // -----------------------------------------------------------------------
    @GetMapping("/jvm")
    public ResponseEntity<Map<String, Object>> jvmDemo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "JVM Internals");

        // String pool demo
        String a = "hello";
        String b = "hello";
        String c = new String("hello");
        result.put("stringPool", Map.of(
            "literal_literal_==",  a == b,    // true — same pool ref
            "literal_new_==",      a == c,    // false — c is on heap
            "literal_new_equals",  a.equals(c)  // true — same content
        ));

        result.put("classLoader_String",  String.class.getClassLoader() == null ? "Bootstrap (null)" : String.class.getClassLoader().toString());
        result.put("classLoader_This",    this.getClass().getClassLoader().toString());

        result.put("referenceTypes", Map.of(
            "Strong", "Never GC'd while strongly reachable",
            "Soft",   "Collected only under memory pressure — use for caches",
            "Weak",   "Collected at next GC — use for WeakHashMap, listener registries",
            "Phantom","Always returns null; used with ReferenceQueue to detect finalization"
        ));

        result.put("keyPoints", List.of(
            "String literals are interned in String pool (Metaspace); new String() goes to heap",
            "== compares references; equals() compares content",
            "Class loading: Bootstrap → Platform → Application (parent-delegation prevents overriding java.lang.String)",
            "Heap: Eden (new objects) → Survivor (survive minor GC) → Old Gen (long-lived)",
            "PermGen removed in Java 8 — replaced by Metaspace (grows dynamically)"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // Exceptions
    // -----------------------------------------------------------------------
    @GetMapping("/exceptions")
    public ResponseEntity<Map<String, Object>> exceptionsDemo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "Exception Handling");

        // try-with-resources + suppressed
        result.put("suppressedExceptionBehavior",
            "When both body and close() throw, body exception is primary; close() exception is added as suppressed (e.getSuppressed())");

        // finally return override
        result.put("finallyReturnOverride",
            "If finally block has return statement, it OVERRIDES the try block return — avoid return in finally");

        result.put("keyPoints", List.of(
            "Checked exceptions (IOException) — compiler enforces handling; prefer unchecked in modern Spring apps",
            "Unchecked (RuntimeException) — no forced handling; use for programming errors / domain exceptions",
            "Always chain cause: new OrderException('msg', originalException) — never discard root cause",
            "try-with-resources auto-closes in REVERSE declaration order",
            "Multi-catch: catch (A | B e) — e is effectively final, can't reassign",
            "finally ALWAYS runs except: System.exit(), JVM crash, infinite loop before finally",
            "Custom exceptions: extend RuntimeException, add domain fields (userId, orderId)"
        ));

        try {
            throw new ExceptionHandlingDemo.UserNotFoundException(42L);
        } catch (ExceptionHandlingDemo.UserNotFoundException e) {
            result.put("customException_message", e.getMessage());
            result.put("customException_userId",  e.getUserId());
        }

        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // Design Patterns
    // -----------------------------------------------------------------------
    @GetMapping("/patterns")
    public ResponseEntity<Map<String, Object>> patternsDemo() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("topic", "Design Patterns");

        // Builder
        var request = patternsDemo.buildRequest();
        result.put("builder_httpRequest", "POST request built with fluent API");

        // Strategy
        List<String> names = new ArrayList<>(List.of("Charlie", "Alice", "Bob"));
        names.sort(String::compareTo);
        result.put("strategy_sortedNames", names);

        // Template Method
        var html = new DesignPatternsDemo.HtmlReport().generate();
        var csv  = new DesignPatternsDemo.CsvReport().generate();
        result.put("templateMethod_html", html);
        result.put("templateMethod_csv",  csv);

        // Chain of Responsibility
        result.put("chain_validRequest",   patternsDemo.processRequest("GET /api?token=valid"));
        result.put("chain_invalidRequest", patternsDemo.processRequest("GET /api"));

        result.put("patterns", Map.of(
            "Singleton",          "Enum singleton best; Spring beans are container-managed singletons",
            "Builder",            "Complex object construction; Lombok @Builder; UriComponentsBuilder",
            "FactoryMethod",      "Subclass decides instantiation; ApplicationContext.getBean()",
            "Adapter",            "Wrap incompatible interface; HandlerAdapter in Spring MVC",
            "Decorator",          "Add behavior at runtime; @Transactional/@Cacheable AOP proxies",
            "Facade",             "Simple interface over complex subsystem; JdbcTemplate",
            "Strategy",           "Swap algorithms; @Qualifier selects PaymentGateway impl",
            "Observer",           "One-to-many events; @EventListener / ApplicationEventPublisher",
            "TemplateMethod",     "Algorithm skeleton; JdbcTemplate.execute()",
            "ChainOfResponsibility", "SecurityFilterChain; HandlerInterceptor"
        ));
        return ResponseEntity.ok(result);
    }

    // -----------------------------------------------------------------------
    // All topics summary
    // -----------------------------------------------------------------------
    @GetMapping("/all")
    public ResponseEntity<Map<String, Object>> allTopics() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("project", "40 — Core Java Masterclass");
        result.put("topics", List.of(
            "GET /api/demo/collections — HashMap internals, LRU cache, ConcurrentHashMap, PriorityQueue",
            "GET /api/demo/java8       — Streams, Optional, CompletableFuture, functional interfaces",
            "GET /api/demo/java21      — record, sealed, switch expressions, pattern matching",
            "GET /api/demo/solid       — SRP, OCP, LSP, ISP, DIP with Spring examples",
            "GET /api/demo/concurrency — synchronized, ReentrantLock, AtomicInteger, CountDownLatch, ThreadPool",
            "GET /api/demo/jvm         — String pool, reference types, class loading",
            "GET /api/demo/exceptions  — checked vs unchecked, custom exceptions, try-with-resources",
            "GET /api/demo/patterns    — Singleton, Builder, Strategy, Observer, Template Method, Chain"
        ));
        result.put("interviewPriority", Map.of(
            "P0_mustKnow", List.of(
                "HashMap internals (hash, bucket, tree threshold, load factor)",
                "equals() + hashCode() contract",
                "Stream API — groupingBy, flatMap, collectors",
                "Optional — orElse vs orElseGet (lazy evaluation)",
                "record classes — why, compact constructor",
                "SOLID — all 5 principles with examples",
                "synchronized vs volatile vs AtomicInteger",
                "ThreadPoolExecutor task execution flow",
                "Deadlock — 4 conditions, prevention strategies"
            ),
            "P1_important", List.of(
                "CompletableFuture — thenCompose vs thenApply vs thenCombine",
                "sealed + switch expression exhaustiveness",
                "ConcurrentHashMap CAS internals",
                "WeakReference vs SoftReference",
                "Custom exception hierarchy",
                "Strategy, Builder, Observer, Decorator patterns"
            )
        ));
        return ResponseEntity.ok(result);
    }
}
