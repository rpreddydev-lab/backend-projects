package com.corejava.jvm;

import java.lang.ref.*;
import java.util.*;

/**
 * INTERVIEW TOPIC: JVM Internals — References, String Pool, Class Loading
 */
public class JvmInternalsDemo {

    // =======================================================================
    // 1. Reference Types
    // =======================================================================

    /**
     * STRONG reference — default; object is never GC'd while strongly reachable
     */
    public void strongReferenceDemo() {
        String strong = "Hello";  // strong reference
        // strong = null;         // only then becomes eligible for GC
    }

    /**
     * SOFT reference — collected only when JVM is low on memory
     * Use case: memory-sensitive caches (JVM will clear before OutOfMemoryError)
     */
    public void softReferenceDemo() {
        SoftReference<byte[]> softRef = new SoftReference<>(new byte[1024 * 1024]); // 1 MB
        byte[] data = softRef.get(); // returns null if GC'd
        if (data != null) {
            System.out.println("Still in memory: " + data.length);
        }
        // SoftReference cleared only under memory pressure — good for image caches
    }

    /**
     * WEAK reference — collected at the NEXT GC run (when no strong/soft refs exist)
     * Use case: canonicalising maps (WeakHashMap), listener registries
     */
    public void weakReferenceDemo() {
        String key = new String("mykey");  // must be 'new' — NOT interned
        WeakReference<String> weakRef = new WeakReference<>(key);

        System.out.println("Before null: " + weakRef.get()); // "mykey"
        key = null;  // remove strong reference
        System.gc(); // request GC (not guaranteed)
        System.out.println("After GC: " + weakRef.get());    // likely null

        // WeakHashMap — keys are weakly referenced
        // Entries are automatically removed when key is only weakly reachable
        Map<Object, String> weakMap = new WeakHashMap<>();
        Object mapKey = new Object();
        weakMap.put(mapKey, "value");
        mapKey = null; // after GC, entry is removed from map automatically
    }

    /**
     * PHANTOM reference — always returns null; used with ReferenceQueue to know WHEN object is finalized
     * Use case: off-heap memory cleanup, native resource deallocation
     */
    public void phantomReferenceDemo() {
        ReferenceQueue<Object> queue = new ReferenceQueue<>();
        Object obj = new Object();
        PhantomReference<Object> phantom = new PhantomReference<>(obj, queue);

        System.out.println("get() always: " + phantom.get()); // always null

        obj = null;
        System.gc();

        // After GC, phantom ref is enqueued — we know object was finalized
        // This is how Cleaner (Java 9+) works — replaces finalize()
        Reference<?> ref = queue.poll();
        if (ref != null) System.out.println("Object was GC'd — clean up native resources");

        // Reference strength hierarchy (weakest to strongest):
        // Phantom < Weak < Soft < Strong
        // GC breaks the weakest reachable reference first
    }

    // =======================================================================
    // 2. String Pool / String Interning
    // =======================================================================
    public void stringPoolDemo() {
        // String literals are INTERNED automatically — stored in String pool (PermGen → Metaspace)
        String a = "hello";
        String b = "hello";
        System.out.println(a == b);        // TRUE  — same pool reference
        System.out.println(a.equals(b));   // TRUE

        // new String() creates a NEW object on the HEAP — NOT in the pool
        String c = new String("hello");
        String d = new String("hello");
        System.out.println(c == d);        // FALSE — different heap objects
        System.out.println(c.equals(d));   // TRUE  — same content

        // intern() — put the string into the pool and return pool reference
        String e = new String("hello").intern();
        System.out.println(a == e);        // TRUE — e now points to pool string

        // StringBuilder — mutable, NOT thread-safe (prefer for single-thread string building)
        StringBuilder sb = new StringBuilder();
        sb.append("Hello").append(" ").append("World");
        String result = sb.toString();

        // StringBuffer — mutable, thread-safe (all methods synchronized — slower)
        // Only use StringBuffer when truly shared across threads (rare)

        // String concatenation with + in a loop — BAD (creates new String each iteration)
        String bad = "";
        for (int i = 0; i < 1000; i++) {
            bad += i; // creates 1000 intermediate String objects
        }

        // GOOD: use StringBuilder
        StringBuilder good = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            good.append(i);
        }
        // Note: Java compiler optimizes single-line concatenation ("a" + "b" + "c") to StringBuilder
        // But it CANNOT optimize concatenation inside a loop

        // String.format vs formatted (Java 15+)
        String formatted1 = String.format("Hello %s, you are %d years old", "Alice", 30);
        String formatted2 = "Hello %s, you are %d years old".formatted("Alice", 30);
    }

    // =======================================================================
    // 3. Class Loading
    // =======================================================================
    /**
     * Class Loading — Parent Delegation Model
     *
     * Bootstrap ClassLoader (C++)     — loads rt.jar / java.base (String, Object, etc.)
     *        ↑ parent
     * Extension/Platform ClassLoader  — loads JDK extensions (jre/lib/ext)
     *        ↑ parent
     * Application ClassLoader         — loads classpath classes (your code, dependencies)
     *        ↑ parent
     * Custom ClassLoader              — e.g., OSGi, application server classloaders
     *
     * DELEGATION: when loading "com.example.Foo":
     *   1. Application CL asks Parent (Platform CL)
     *   2. Platform CL asks Parent (Bootstrap CL)
     *   3. Bootstrap CL tries to load — not found → returns to Platform CL
     *   4. Platform CL tries to load — not found → returns to Application CL
     *   5. Application CL loads from classpath → success
     *
     * WHY: prevents user code from overriding java.lang.String (security)
     */
    public void classLoadingDemo() throws ClassNotFoundException {
        // Get the classloader for a class
        ClassLoader appCL = String.class.getClassLoader(); // null = Bootstrap (native)
        ClassLoader myCL  = this.getClass().getClassLoader(); // AppClassLoader

        System.out.println("String loader:  " + appCL); // null (bootstrap)
        System.out.println("MyClass loader: " + myCL);

        // Three phases of class loading:
        // 1. LOADING   — find .class file, create Class<?> object in method area
        // 2. LINKING   — verify bytecode, allocate static fields (set to defaults), resolve symbolic refs
        // 3. INITIALISATION — run static initialisers (static blocks, static field assignments)

        // Static initialisation order
        System.out.println(StaticInitOrder.message); // triggers class init
    }

    static class StaticInitOrder {
        static String message;
        static {
            // Runs exactly once, when class is first loaded
            message = "Initialized!";
            System.out.println("Static block ran");
        }
    }

    // =======================================================================
    // 4. JVM Memory Areas
    // =======================================================================
    /**
     * JVM Memory Layout:
     *
     * HEAP (shared by all threads)
     *   Young Generation
     *     Eden space       — new objects allocated here
     *     Survivor 0 (S0)  — live objects after minor GC
     *     Survivor 1 (S1)  — alternates with S0
     *   Old Generation (Tenured) — objects surviving multiple minor GCs
     *
     * METASPACE (Java 8+ — replaces PermGen)
     *   Class metadata, method bytecode, runtime constant pool
     *   Grows dynamically (limited by -XX:MaxMetaspaceSize)
     *
     * STACK (per-thread)
     *   Method frames — local variables, operand stack, frame data
     *   New frame pushed on each method call, popped on return
     *   StackOverflowError = stack too deep (infinite recursion)
     *
     * CODE CACHE
     *   JIT-compiled native code — -XX:ReservedCodeCacheSize
     *
     * DIRECT MEMORY (off-heap)
     *   java.nio.ByteBuffer.allocateDirect()
     *   Not subject to GC — managed by Cleaner/finalize
     *   -XX:MaxDirectMemorySize
     */

    // =======================================================================
    // 5. Immutability — String is Immutable
    // =======================================================================
    public void immutabilityDemo() {
        String s = "hello";
        s.toUpperCase(); // returns new String, does NOT modify s
        System.out.println(s); // still "hello"

        // String immutability benefits:
        // 1. Thread safety — no synchronization needed
        // 2. String pool — can safely share references
        // 3. Hashcode caching — computed once, cached (HashMap key performance)
        // 4. Security — class names, network connections, file paths can't be changed after construction

        // Creating immutable classes:
        // 1. Make class final (prevent subclassing)
        // 2. Make all fields private final
        // 3. No setters
        // 4. If field is mutable (List, Date), return defensive copies from getters
    }

    // Immutable class example
    public final class ImmutablePoint {
        private final int x;
        private final int y;
        private final List<String> tags;

        public ImmutablePoint(int x, int y, List<String> tags) {
            this.x = x;
            this.y = y;
            this.tags = List.copyOf(tags); // defensive copy of mutable input
        }

        public int getX() { return x; }
        public int getY() { return y; }
        public List<String> getTags() { return tags; } // unmodifiable list — safe
    }
}
