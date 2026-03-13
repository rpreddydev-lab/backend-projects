package com.corejava.java21;

import java.util.*;

/**
 * INTERVIEW TOPIC: Java 9–21 Modern Language Features
 *
 * Covers: var, record, sealed classes, switch expressions,
 *         pattern matching instanceof, text blocks, SequencedCollection,
 *         and structured concurrency notes.
 */
public class Java21FeaturesDemo {

    // -----------------------------------------------------------------------
    // 1. var — Local Variable Type Inference (Java 10)
    // -----------------------------------------------------------------------
    public void varDemo() {
        var list   = new ArrayList<String>();  // inferred as ArrayList<String>
        var map    = new HashMap<String, Integer>();
        var entry  = Map.entry("key", 42);

        // var in for loops
        for (var item : list) {
            var upper = item.toUpperCase();
        }

        // var CANNOT be used for:
        // - method parameters or return types
        // - fields
        // - when initialiser is null (type unknown)
        // var x = null;  // compile error

        // Interview note: var does NOT mean dynamic typing — type is fixed at compile time
        // The bytecode is identical to declaring the explicit type
    }

    // -----------------------------------------------------------------------
    // 2. record classes (Java 16+) — immutable data carriers
    // -----------------------------------------------------------------------

    // Generates: constructor, getters (name()/age()), equals, hashCode, toString
    public record Person(String name, int age) {

        // Compact constructor — validation without re-assigning fields
        public Person {
            Objects.requireNonNull(name, "name must not be null");
            if (age < 0) throw new IllegalArgumentException("age must be non-negative");
            name = name.trim();  // can transform before assignment
        }

        // Custom additional method
        public boolean isAdult() {
            return age >= 18;
        }

        // Records CAN have static fields and methods
        public static Person anonymous() {
            return new Person("Anonymous", 0);
        }

        // Records CANNOT:
        // - extend classes (implicitly extends Record)
        // - declare instance fields (only record components)
        // - be mutable (components are final)
    }

    // Records work great as DTOs — replaces @Data @AllArgsConstructor Lombok boilerplate
    public record ProductDto(Long id, String name, double price) {}

    // Records implement interfaces
    public interface Printable { void print(); }
    public record LogEntry(String message, java.time.Instant timestamp) implements Printable {
        @Override public void print() { System.out.println(timestamp + " " + message); }
    }

    // -----------------------------------------------------------------------
    // 3. sealed classes (Java 17+) — closed type hierarchies
    // -----------------------------------------------------------------------
    public sealed interface Shape permits Circle, Rectangle, Triangle {}

    public record Circle(double radius)                 implements Shape {}
    public record Rectangle(double width, double height) implements Shape {}
    public final class Triangle implements Shape {
        private final double base, height;
        public Triangle(double base, double height) { this.base = base; this.height = height; }
        public double base()   { return base; }
        public double height() { return height; }
    }

    // Sealed class with permits
    public sealed abstract class Animal permits Dog, Cat, Bird {}
    public final class Dog  extends Animal { public String sound() { return "Woof"; } }
    public final class Cat  extends Animal { public String sound() { return "Meow"; } }
    public non-sealed class Bird extends Animal {} // non-sealed: can be extended freely

    // -----------------------------------------------------------------------
    // 4. switch expressions (Java 14+) — exhaustive, returns a value
    // -----------------------------------------------------------------------
    public double calculateArea(Shape shape) {
        // Arrow syntax — no fall-through, returns value directly
        return switch (shape) {
            case Circle c            -> Math.PI * c.radius() * c.radius();
            case Rectangle r         -> r.width() * r.height();
            case Triangle t          -> 0.5 * t.base() * t.height();
        };
        // If not exhaustive → compile error (sealed ensures all cases covered)
    }

    // switch with yield — multi-statement case arm
    public String classify(int n) {
        return switch (n) {
            case 0       -> "zero";
            case 1, 2, 3 -> "small";     // multiple labels
            default      -> {
                String category = n < 0 ? "negative" : "large";
                yield category + " (" + n + ")"; // yield = return value from block
            }
        };
    }

    // Traditional switch statement (not expression) — still valid, uses break
    public String oldSwitch(int day) {
        String result;
        switch (day) {
            case 1: result = "Mon"; break;
            case 2: result = "Tue"; break;
            default: result = "Other";
        }
        return result;
    }

    // -----------------------------------------------------------------------
    // 5. Pattern matching instanceof (Java 16+)
    // -----------------------------------------------------------------------
    public void patternMatchingDemo() {
        Object obj = "Hello World";

        // Old style — explicit cast after check
        if (obj instanceof String) {
            String s = (String) obj;  // redundant cast
            System.out.println(s.length());
        }

        // New style — binding variable in instanceof check
        if (obj instanceof String s) {
            System.out.println(s.length());  // s is String here, no cast needed
        }

        // With additional condition (guard)
        if (obj instanceof String s && s.length() > 5) {
            System.out.println("Long string: " + s);
        }

        // Pattern matching in switch (Java 21)
        String description = switch (obj) {
            case Integer i -> "Integer: " + i;
            case String s when s.isEmpty() -> "Empty string";
            case String s  -> "String of length " + s.length();
            case null      -> "null value";
            default        -> "Other type: " + obj.getClass().getSimpleName();
        };
    }

    // -----------------------------------------------------------------------
    // 6. Text blocks (Java 15+)
    // -----------------------------------------------------------------------
    public void textBlocksDemo() {
        // Old style
        String json = "{\n  \"name\": \"Alice\",\n  \"age\": 30\n}";

        // Text block — indent is automatically stripped to common leading whitespace
        String jsonBlock = """
                {
                  "name": "Alice",
                  "age": 30
                }
                """;

        // SQL query
        String sql = """
                SELECT u.name, COUNT(o.id) AS order_count
                FROM users u
                LEFT JOIN orders o ON u.id = o.user_id
                WHERE u.active = true
                GROUP BY u.name
                HAVING COUNT(o.id) > 5
                ORDER BY order_count DESC
                """;

        // HTML template
        String html = """
                <html>
                  <body>
                    <h1>Hello, %s!</h1>
                  </body>
                </html>
                """.formatted("Alice");

        // Text block rules:
        // - Opening """ must be followed by newline
        // - Closing """ position determines indentation stripping
        // - Trailing spaces are stripped from each line
        // - Use \s at end of line to preserve trailing space
    }

    // -----------------------------------------------------------------------
    // 7. SequencedCollection (Java 21)
    // -----------------------------------------------------------------------
    public void sequencedCollectionDemo() {
        // SequencedCollection adds getFirst(), getLast(), addFirst(), addLast(), reversed()
        // Implemented by: ArrayList, LinkedList, ArrayDeque, LinkedHashSet, TreeSet

        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        String first = list.getFirst();  // "a"  (was: list.get(0))
        String last  = list.getLast();   // "c"  (was: list.get(list.size()-1))
        list.addFirst("z");              // ["z","a","b","c"]
        list.addLast("y");               // ["z","a","b","c","y"]
        List<String> rev = list.reversed(); // view — not a copy, mutates through

        // SequencedMap adds firstEntry(), lastEntry(), putFirst(), putLast(), reversed()
        LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
        map.put("one", 1);
        map.put("two", 2);
        Map.Entry<String, Integer> firstEntry = map.firstEntry();
    }

    // -----------------------------------------------------------------------
    // 8. Records as interview DTO pattern
    // -----------------------------------------------------------------------
    public void recordsAsDto() {
        // Decompose record with pattern matching (Java 21)
        record Point(int x, int y) {}

        Object obj = new Point(3, 4);
        if (obj instanceof Point(int x, int y)) {   // record pattern
            System.out.println("x=" + x + ", y=" + y);
        }
    }

    // -----------------------------------------------------------------------
    // Summary: Java version feature map
    // -----------------------------------------------------------------------
    /*
     * Java 8:  Lambdas, Streams, Optional, default methods, CompletableFuture, LocalDate
     * Java 9:  Modules, List.of/Map.of/Set.of factory methods, Stream.takeWhile/dropWhile
     * Java 10: var
     * Java 11: String.isBlank/strip/lines/repeat, Files.readString/writeString, HTTP Client
     * Java 12: switch expression (preview)
     * Java 14: record (preview), switch expression (standard), NullPointerException message improvements
     * Java 15: text blocks (standard), sealed classes (preview)
     * Java 16: record (standard), pattern matching instanceof (standard)
     * Java 17: sealed classes (standard), LTS
     * Java 21: Virtual threads (standard), record patterns, switch pattern matching, SequencedCollection, LTS
     */
}
