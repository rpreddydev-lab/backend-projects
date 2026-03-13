package com.jvmperformance.gc;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.lang.management.*;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * GC Monitor — queries JVM GC MBeans to report collector names,
 * collection counts, and times. Demonstrates JMX monitoring in Spring.
 */
@Service
@Slf4j
public class GcMonitorService {

    private final List<GarbageCollectorMXBean> gcBeans =
            ManagementFactory.getGarbageCollectorMXBeans();

    /**
     * Returns live GC stats from all registered collectors.
     */
    public List<Map<String, Object>> getGcStats() {
        return gcBeans.stream().map(gc -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name",           gc.getName());
            m.put("collectionCount",gc.getCollectionCount());
            m.put("collectionTimeMs", gc.getCollectionTime());
            m.put("memoryPoolNames", List.of(gc.getMemoryPoolNames()));
            return m;
        }).toList();
    }

    /**
     * Returns memory pool usage — heap (Eden, Survivor, Old) and non-heap (Metaspace).
     */
    public List<Map<String, Object>> getMemoryPools() {
        return ManagementFactory.getMemoryPoolMXBeans().stream().map(pool -> {
            MemoryUsage usage = pool.getUsage();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name",      pool.getName());
            m.put("type",      pool.getType().toString());
            m.put("usedBytes", usage.getUsed());
            m.put("maxBytes",  usage.getMax());
            m.put("usedMb",    usage.getUsed() / (1024 * 1024));
            m.put("maxMb",     usage.getMax() > 0 ? usage.getMax() / (1024 * 1024) : -1);
            return m;
        }).toList();
    }

    /**
     * Forces System.gc() — useful for demonstration, never do in production!
     */
    public String triggerGc() {
        long before = Runtime.getRuntime().freeMemory();
        System.gc();
        long after = Runtime.getRuntime().freeMemory();
        String msg = "GC triggered. Free memory: %d MB -> %d MB (freed %d KB)"
                .formatted(before / (1024*1024), after / (1024*1024), (after - before) / 1024);
        log.info(msg);
        return msg;
    }
}
