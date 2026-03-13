package com.corejava.java8;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import java.util.stream.*;

/**
 * INTERVIEW TOPIC: Java 8 — Streams, Optional, CompletableFuture, Functional Interfaces
 */
public class Java8FeaturesDemo {

    // -----------------------------------------------------------------------
    // 1. Functional Interfaces
    // -----------------------------------------------------------------------
    public void functionalInterfacesDemo() {
        // Predicate<T>  — T → boolean
        Predicate<String> isLong  = s -> s.length() > 5;
        Predicate<String> startA   = s -> s.startsWith("A");
        Predicate<String> combined   = isLong.and(startA);       // AND
        Predicate<String> either     = isLong.or(startA);        // OR
        Predicate<String> notLong    = isLong.negate();          // NOT

        // Function<T, R>  — T → R
        Function<String, Integer> length = String::length;
        Function<String, String>  upper  = String::toUpperCase;
        Function<String, Integer> composed = upper.andThen(length); // upper THEN length
        Function<String, Integer> same   = length.compose(upper);   // upper FIRST, then length

        // BiFunction<T, U, R>  — T, U → R
        BiFunction<String, Integer, String> repeat = (s, n) -> s.repeat(n);

        // Supplier<T>  — () → T (lazy supplier, no input)
        Supplier<List<String>> listFactory = ArrayList::new;

        // Consumer<T>  — T → void
        Consumer<String> print    = System.out::println;
        Consumer<String> printLen = s -> System.out.println(s.length());
        Consumer<String> both     = print.andThen(printLen);  // chain consumers

        // UnaryOperator<T> — special Function<T,T>
        UnaryOperator<String> trim = String::trim;

        // BinaryOperator<T> — special BiFunction<T,T,T>
        BinaryOperator<Integer> add = Integer::sum;
    }

    // -----------------------------------------------------------------------
    // 2. Stream API
    // -----------------------------------------------------------------------
    public void streamApiDemo() {
        List<String> names = List.of("Alice", "Bob", "Charlie", "Dave", "Eve", "Alice");

        // ---- Intermediate operations (lazy — not executed until terminal) ----
        Stream<String> stream = names.stream()
                .filter(s -> s.length() > 3)          // filter
                .map(String::toUpperCase)              // transform
                .distinct()                            // remove duplicates
                .sorted()                              // natural order
                .limit(3)                              // max 3 elements
                .skip(1);                              // skip first 1

        // ---- Terminal operations ----
        long count  = names.stream().filter(s -> s.startsWith("A")).count();
        Optional<String> first = names.stream().filter(s -> s.startsWith("A")).findFirst();
        boolean anyMatch  = names.stream().anyMatch(s -> s.equals("Bob"));
        boolean allMatch  = names.stream().allMatch(s -> !s.isEmpty());
        boolean noneMatch = names.stream().noneMatch(s -> s.equals("Zara"));

        // reduce — fold left
        Optional<String> concat = names.stream().reduce((a, b) -> a + "," + b);
        int totalLen = names.stream().mapToInt(String::length).sum();
        OptionalDouble avg = names.stream().mapToInt(String::length).average();

        // ---- Collectors ----
        List<String> filtered   = names.stream().filter(s -> s.length() > 3).collect(Collectors.toList());
        Set<String>  unique     = names.stream().collect(Collectors.toSet());
        String       joined     = names.stream().collect(Collectors.joining(", ", "[", "]"));

        // groupingBy — returns Map<key, List<value>>
        Map<Integer, List<String>> byLength = names.stream()
                .collect(Collectors.groupingBy(String::length));

        // groupingBy with downstream collector
        Map<Integer, Long> countByLength = names.stream()
                .collect(Collectors.groupingBy(String::length, Collectors.counting()));

        // partitioningBy — splits into true/false groups
        Map<Boolean, List<String>> partition = names.stream()
                .collect(Collectors.partitioningBy(s -> s.length() > 3));

        // toMap — unique keys required (or provide merge function for duplicates)
        Map<String, Integer> nameLengthMap = names.stream()
                .distinct()
                .collect(Collectors.toMap(Function.identity(), String::length));

        // flatMap — flatten nested lists
        List<List<Integer>> nested = List.of(List.of(1, 2), List.of(3, 4), List.of(5));
        List<Integer> flat = nested.stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toList()); // [1,2,3,4,5]

        // peek — side effect for debugging (does NOT consume stream)
        names.stream()
                .peek(n -> System.out.println("before: " + n))
                .filter(n -> n.length() > 3)
                .peek(n -> System.out.println("after:  " + n))
                .forEach(System.out::println);
    }

    // -----------------------------------------------------------------------
    // 3. Optional — avoid NullPointerException
    // -----------------------------------------------------------------------
    public void optionalDemo() {
        Optional<String> present = Optional.of("hello");
        Optional<String> empty   = Optional.empty();
        Optional<String> nullable = Optional.ofNullable(null); // safe for nullable input

        // map — transform value if present
        Optional<Integer> len = present.map(String::length); // Optional[5]

        // flatMap — use when mapping function returns Optional itself
        Optional<String> trimmed = present.flatMap(s -> {
            String t = s.trim();
            return t.isEmpty() ? Optional.empty() : Optional.of(t);
        });

        // filter — keep only if condition matches
        Optional<String> long_ = present.filter(s -> s.length() > 3);

        // orElse        — always evaluates default expression (even if present!)
        // orElseGet     — lazy: only evaluates supplier if empty  ← PREFER this
        // orElseThrow   — throw if empty
        String v1 = empty.orElse("default");
        String v2 = empty.orElseGet(() -> computeDefault());   // lazy — preferred
        String v3 = present.orElseThrow(() -> new RuntimeException("Missing!"));

        // ifPresent / ifPresentOrElse
        present.ifPresent(System.out::println);
        empty.ifPresentOrElse(System.out::println, () -> System.out.println("empty"));

        // ANTI-PATTERN: Optional.get() without isPresent() check → NoSuchElementException
        // Optional.isPresent() + Optional.get() = verbose; use orElse/map/ifPresent instead
        // Do NOT use Optional as a method parameter — use overloading instead
        // Do NOT use Optional as a Map value — use Map.getOrDefault() instead
    }

    // -----------------------------------------------------------------------
    // 4. CompletableFuture — async non-blocking composition
    // -----------------------------------------------------------------------
    public void completableFutureDemo() throws Exception {
        // supplyAsync — run in ForkJoinPool.commonPool() (or custom executor)
        CompletableFuture<String> cf1 = CompletableFuture.supplyAsync(() -> fetchUser(1));
        CompletableFuture<String> cf2 = CompletableFuture.supplyAsync(() -> fetchUser(2));

        // thenApply — transform result (like Stream.map); runs on same thread as previous stage
        CompletableFuture<Integer> lenFuture = cf1.thenApply(String::length);

        // thenApplyAsync — transform on a new thread
        CompletableFuture<Integer> lenAsync = cf1.thenApplyAsync(String::length);

        // thenCompose — chain futures (like Stream.flatMap); avoids nesting
        CompletableFuture<String> chained = cf1.thenCompose(user -> fetchOrdersFor(user));

        // thenCombine — combine TWO independent futures when both complete
        CompletableFuture<String> combined = cf1.thenCombine(cf2,
                (user1, user2) -> user1 + " & " + user2);

        // allOf — wait for ALL futures (returns CompletableFuture<Void>)
        CompletableFuture<Void> all = CompletableFuture.allOf(cf1, cf2);
        all.join(); // block until all complete

        // anyOf — complete as soon as ANY one completes (result type is Object)
        CompletableFuture<Object> any = CompletableFuture.anyOf(cf1, cf2);

        // Exception handling
        CompletableFuture<String> safe = cf1
                .exceptionally(ex -> "fallback-user")            // recover from exception
                .handle((result, ex) -> ex != null ? "error" : result); // always runs

        // thenAccept — consume result (no return value)
        cf1.thenAccept(user -> System.out.println("Got user: " + user));

        // runAsync — run Runnable asynchronously (no return value)
        CompletableFuture<Void> fire = CompletableFuture.runAsync(() -> sendEmail("test@test.com"));

        // join() blocks (like get() but throws unchecked CompletionException)
        String result = combined.join();
    }

    // -----------------------------------------------------------------------
    // 5. Default and static interface methods (Java 8)
    // -----------------------------------------------------------------------
    interface Greeter {
        String greet(String name);              // abstract

        default String greetPolitely(String name) {  // default — subclasses can override
            return "Dear " + greet(name);
        }

        static Greeter formal() {               // static factory on interface
            return name -> "Good day, " + name;
        }
    }

    // -----------------------------------------------------------------------
    // 6. Method References
    // -----------------------------------------------------------------------
    public void methodReferencesDemo() {
        // Static method reference
        Function<String, Integer> parse = Integer::parseInt;

        // Instance method reference on a particular instance
        String prefix = "Hello";
        Predicate<String> startsWith = prefix::startsWith; // prefix.startsWith(s)

        // Instance method reference on an arbitrary instance of a type
        Function<String, String> upper = String::toUpperCase; // s.toUpperCase()

        // Constructor reference
        Function<String, StringBuilder> sb = StringBuilder::new;

        // Using in streams
        List<String> names = List.of("alice", "bob");
        names.stream()
                .map(String::toUpperCase)         // instance method reference
                .forEach(System.out::println);    // static instance of System.out
    }

    // helpers
    private String computeDefault() { return "default"; }
    private String fetchUser(int id) { return "User-" + id; }
    private CompletableFuture<String> fetchOrdersFor(String user) {
        return CompletableFuture.completedFuture("Orders for " + user);
    }
    private void sendEmail(String email) { System.out.println("Sending to " + email); }
}
