package com.jvmperformance.heap;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.*;

/**
 * Heap analysis service — demonstrates heap allocation patterns,
 * object allocation rates, and memory pressure scenarios.
 */
@Service
@Slf4j
public class HeapAnalysisService {

    private final MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();

    /**
     * Heap summary: used, committed, max — all in MB.
     */
    public Map<String, Object> getHeapSummary() {
        MemoryUsage heap    = memBean.getHeapMemoryUsage();
        MemoryUsage nonHeap = memBean.getNonHeapMemoryUsage();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("heap_used_mb",      heap.getUsed() / (1024L * 1024));
        m.put("heap_committed_mb", heap.getCommitted() / (1024L * 1024));
        m.put("heap_max_mb",       heap.getMax() / (1024L * 1024));
        m.put("heap_usage_pct",    heap.getMax() > 0
                ? (double) heap.getUsed() / heap.getMax() * 100 : -1);
        m.put("nonheap_used_mb",   nonHeap.getUsed() / (1024L * 1024));
        m.put("processors",        Runtime.getRuntime().availableProcessors());
        m.put("jvm_name",          ManagementFactory.getRuntimeMXBean().getVmName());
        m.put("jvm_version",       ManagementFactory.getRuntimeMXBean().getVmVersion());
        m.put("uptime_sec",        ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        return m;
    }

    /**
     * Short-lived object allocation — demonstrates Young Gen pressure.
     * Each call allocates @param count byte arrays then discards them.
     */
    public Map<String, Object> allocateShortLived(int count, int sizeKb) {
        long before = memBean.getHeapMemoryUsage().getUsed();
        long t = System.nanoTime();

        for (int i = 0; i < count; i++) {
            byte[] arr = new byte[sizeKb * 1024];
            arr[0] = 1; // touch to prevent elimination
        }

        long elapsed = System.nanoTime() - t;
        long after = memBean.getHeapMemoryUsage().getUsed();

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("allocations", count);
        r.put("sizeKb",      sizeKb);
        r.put("totalAllocatedMb", (long) count * sizeKb / 1024);
        r.put("heapDeltaKb", (after - before) / 1024);
        r.put("elapsedMs",   elapsed / 1_000_000);
        return r;
    }

    /**
     * Demonstrates StringBuilder vs String concatenation performance.
     * Classic heap allocation benchmark.
     */
    public Map<String, Object> benchmarkStringBuilding(int iterations) {
        // String concatenation — creates many intermediate objects
        long t1 = System.nanoTime();
        String s = "";
        for (int i = 0; i < iterations; i++) {
            s += "x";
        }
        long concat = System.nanoTime() - t1;

        // StringBuilder — reuses buffer
        long t2 = System.nanoTime();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < iterations; i++) {
            sb.append("x");
        }
        String result = sb.toString();
        long builder = System.nanoTime() - t2;

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("iterations",          iterations);
        r.put("concatNs",            concat);
        r.put("stringBuilderNs",     builder);
        r.put("speedupFactor",       concat > 0 ? (double) concat / builder : 0);
        r.put("resultLength",        result.length());
        return r;
    }

    /**
     * Demonstrates object pooling — Integer cache range.
     * Shows that Integer.valueOf(-128 to 127) returns cached instances.
     */
    public Map<String, Object> integerCacheDemo() {
        // Within cache range — same object
        Integer a = Integer.valueOf(100);
        Integer b = Integer.valueOf(100);
        // Outside cache range — different objects
        Integer c = Integer.valueOf(200);
        Integer d = Integer.valueOf(200);

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("cached_100_same_reference",   a == b);
        r.put("uncached_200_same_reference", c == d);
        r.put("cache_range",                 "-128 to 127");
        r.put("explanation",
              "Integer.valueOf() caches instances in range [-128, 127]. " +
              "Outside that range, new objects are allocated on each call.");
        return r;
    }
}
