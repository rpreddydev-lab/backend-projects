package com.jvmperformance.thread;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread analysis service — reports thread states, detects deadlocks,
 * and produces lightweight thread dumps via JMX.
 */
@Service
@Slf4j
public class ThreadDumpService {

    private final ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();

    /** Thread count summary. */
    public Map<String, Object> getThreadSummary() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("liveThreads",          threadBean.getThreadCount());
        m.put("daemonThreads",        threadBean.getDaemonThreadCount());
        m.put("peakThreads",          threadBean.getPeakThreadCount());
        m.put("totalStartedThreads",  threadBean.getTotalStartedThreadCount());
        m.put("cpuTimeEnabled",       threadBean.isThreadCpuTimeEnabled());
        return m;
    }

    /** Per-thread state breakdown. */
    public Map<String, Long> getThreadStateBreakdown() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Thread.State state : Thread.State.values()) {
            counts.put(state.name(), 0L);
        }
        ThreadInfo[] infos = threadBean.getThreadInfo(threadBean.getAllThreadIds(), 0);
        for (ThreadInfo info : infos) {
            if (info != null) {
                counts.merge(info.getThreadState().name(), 1L, Long::sum);
            }
        }
        return counts;
    }

    /** Lightweight thread dump — top 50 threads. */
    public List<Map<String, Object>> getThreadDump() {
        long[] ids = threadBean.getAllThreadIds();
        int limit = Math.min(ids.length, 50);
        long[] subset = Arrays.copyOf(ids, limit);

        return Arrays.stream(threadBean.getThreadInfo(subset, 5))
                .filter(Objects::nonNull)
                .map(info -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id",          info.getThreadId());
                    m.put("name",        info.getThreadName());
                    m.put("state",       info.getThreadState().name());
                    m.put("blocked",     info.getBlockedCount());
                    m.put("waited",      info.getWaitedCount());
                    List<String> frames = new ArrayList<>();
                    for (StackTraceElement e : info.getStackTrace()) {
                        frames.add(e.toString());
                    }
                    m.put("stackTrace", frames);
                    return m;
                }).toList();
    }

    /**
     * Deadlock detection using ThreadMXBean.findDeadlockedThreads().
     */
    public Map<String, Object> detectDeadlocks() {
        long[] deadlocked = threadBean.findDeadlockedThreads();
        Map<String, Object> result = new LinkedHashMap<>();
        if (deadlocked == null || deadlocked.length == 0) {
            result.put("deadlockDetected", false);
            result.put("deadlockedThreads", Collections.emptyList());
        } else {
            result.put("deadlockDetected", true);
            ThreadInfo[] infos = threadBean.getThreadInfo(deadlocked, true, true);
            List<String> names = new ArrayList<>();
            for (ThreadInfo ti : infos) {
                names.add(ti.getThreadName() + " [" + ti.getThreadState() + "]");
            }
            result.put("deadlockedThreads", names);
        }
        return result;
    }

    /**
     * Creates a brief artificial deadlock for demonstration — resolves itself after 2 s.
     * WARNING: for educational purposes only.
     */
    public Map<String, Object> simulateAndDetectDeadlock() throws InterruptedException {
        Object lock1 = new Object();
        Object lock2 = new Object();

        AtomicReference<Long> t1id = new AtomicReference<>(-1L);
        AtomicReference<Long> t2id = new AtomicReference<>(-1L);
        CountDownLatch latch = new CountDownLatch(2);

        Thread t1 = new Thread(() -> {
            t1id.set(Thread.currentThread().getId());
            synchronized (lock1) {
                latch.countDown();
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}
                synchronized (lock2) { /* unreachable in deadlock */ }
            }
        }, "demo-deadlock-t1");

        Thread t2 = new Thread(() -> {
            t2id.set(Thread.currentThread().getId());
            synchronized (lock2) {
                latch.countDown();
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}
                synchronized (lock1) { /* unreachable in deadlock */ }
            }
        }, "demo-deadlock-t2");

        t1.setDaemon(true);
        t2.setDaemon(true);
        t1.start();
        t2.start();
        latch.await();
        Thread.sleep(200); // let JVM detect deadlock

        Map<String, Object> result = detectDeadlocks();
        // interrupt to release
        t1.interrupt();
        t2.interrupt();
        return result;
    }
}
