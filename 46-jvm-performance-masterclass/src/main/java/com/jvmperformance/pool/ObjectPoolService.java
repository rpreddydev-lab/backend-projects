package com.jvmperformance.pool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * Demonstrates the Object Pool pattern.
 *
 * <p>Object pooling reduces GC pressure by reusing expensive-to-create objects
 * (connections, buffers, parsers, etc.) instead of allocating new ones each call.</p>
 */
@Service
@Slf4j
public class ObjectPoolService {

    // -------------------------------------------------------------------
    // Simple pool implementation backed by a BlockingQueue
    // -------------------------------------------------------------------

    /** Represents an expensive-to-create resource. */
    public static class HeavyResource {
        private final int id;
        private final byte[] buffer; // simulate memory weight

        public HeavyResource(int id) {
            this.id = id;
            this.buffer = new byte[4096]; // 4 KB per resource
        }

        public int getId() { return id; }
        public void reset() { Arrays.fill(buffer, (byte) 0); } // "clean" before reuse
    }

    private final BlockingQueue<HeavyResource> pool;
    private final int poolSize = 10;
    private int nextId = 0;

    public ObjectPoolService() {
        pool = new ArrayBlockingQueue<>(poolSize);
        for (int i = 0; i < poolSize; i++) {
            pool.offer(new HeavyResource(i));
        }
        log.info("Object pool created with {} resources", poolSize);
    }

    /** Borrow + return cycle — demonstrates pooling. */
    public Map<String, Object> benchmarkPooledVsNew(int iterations) {
        // Without pool: allocate a new object each iteration
        long t1 = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            HeavyResource r = new HeavyResource(i);
            r.reset(); // use it
        }
        long withoutPool = System.nanoTime() - t1;

        // With pool: borrow, use, return
        long t2 = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            HeavyResource r = pool.poll();
            if (r == null) r = new HeavyResource(nextId++); // pool exhausted — create
            r.reset();
            pool.offer(r); // return to pool
        }
        long withPool = System.nanoTime() - t2;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("iterations",         iterations);
        result.put("withoutPoolNs",      withoutPool);
        result.put("withPoolNs",         withPool);
        result.put("poolingSpeedup",     withoutPool > 0 ? (double) withoutPool / withPool : 0);
        result.put("currentPoolSize",    pool.size());
        result.put("explanation",
                "Object pooling amortises allocation and GC cost by reusing objects. " +
                "Useful for buffers, connections, parsers, and heavyweight resources.");
        return result;
    }

    /** String intern demo — same content, one JVM reference. */
    public Map<String, Object> stringInternDemo() {
        String s1 = new String("hello"); // explicitly on heap
        String s2 = new String("hello");
        String s3 = s1.intern();
        String s4 = "hello"; // string literal — from string pool

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("s1_equals_s2",        s1.equals(s2));
        r.put("s1_ref_eq_s2",        s1 == s2);
        r.put("s3_ref_eq_s4",        s3 == s4);   // true — same pool entry
        r.put("s3_interned_eq_s4",   s3.equals(s4));
        r.put("explanation",
                "String.intern() returns the canonical pool reference. " +
                "After interning, `s3 == s4` is true because both point to the same " +
                "object in the string pool. Use intern() carefully — overuse can fill Metaspace.");
        return r;
    }
}
