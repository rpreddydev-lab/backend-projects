package com.virtualthreads.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Demonstrates Java 21 concurrency with virtual threads using stable (non-preview) APIs:
 *
 * <ul>
 *   <li>{@link ReentrantLock} — VT-safe locking, no carrier-thread pinning</li>
 *   <li>{@link Executors#newVirtualThreadPerTaskExecutor()} — cheap fan-out</li>
 *   <li>{@link ExecutorService#invokeAll} / {@link ExecutorService#invokeAny} — fan-out patterns</li>
 * </ul>
 */
@Service
public class ConcurrencyDemoService {

    private static final Logger log = LoggerFactory.getLogger(ConcurrencyDemoService.class);

    // ── ReentrantLock (VT-safe) ───────────────────────────────────────────

    private final ReentrantLock vtSafeLock = new ReentrantLock();
    private int safeCounter = 0;

    /** Increments counter — VTs waiting here park without pinning the carrier. */
    public int incrementWithLock() {
        vtSafeLock.lock();
        try {
            return ++safeCounter;
        } finally {
            vtSafeLock.unlock();
        }
    }

    public int getCounter()    { return safeCounter; }
    public void resetCounter() { safeCounter = 0; }

    // ── invokeAll — all tasks must succeed ───────────────────────────────

    /**
     * Runs all tasks concurrently on virtual threads; collects results in order.
     * Throws if any task fails.
     */
    public <T> List<T> runAllOrFail(List<Callable<T>> tasks) throws Exception {
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = exec.invokeAll(tasks);
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get()); // re-throws on failure
            }
            return results;
        }
    }

    // ── invokeAny — race, return first success ────────────────────────────

    /**
     * Races all tasks concurrently on virtual threads; returns the first
     * successful result and cancels the rest.
     */
    public <T> T firstSuccess(List<Callable<T>> tasks) throws Exception {
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            return exec.invokeAny(tasks);
        }
    }

    // ── Fan-out: virtual threads ──────────────────────────────────────────

    /**
     * Submits {@code count} tasks to a virtual-thread executor, each sleeping
     * {@code delayMs} ms, then waits for all to finish.
     *
     * @return total wall-clock time in milliseconds
     */
    public long fanOutVirtualThreads(int count, int delayMs) throws InterruptedException {
        long start = System.currentTimeMillis();
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                final int idx = i;
                futures.add(exec.submit(() -> {
                    Thread.sleep(delayMs);
                    log.debug("VT-{} on {}", idx, Thread.currentThread().getName());
                    return null;
                }));
            }
            for (Future<?> f : futures) {
                try { f.get(); } catch (ExecutionException ignored) {}
            }
        }
        return System.currentTimeMillis() - start;
    }

    // ── Fan-out: platform threads ─────────────────────────────────────────

    /**
     * Runs {@code count} tasks on a fixed platform-thread pool for comparison.
     *
     * @return wall-clock time in milliseconds
     */
    public long fanOutPlatformThreads(int count, int delayMs) throws InterruptedException {
        long start = System.currentTimeMillis();
        int poolSize = Math.min(count, 200);
        try (ExecutorService pool = Executors.newFixedThreadPool(poolSize)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    try { Thread.sleep(delayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    return null;
                }));
            }
            for (Future<?> f : futures) {
                try { f.get(); } catch (ExecutionException ignored) {}
            }
        }
        return System.currentTimeMillis() - start;
    }

    /** Returns metadata about the current thread. */
    public static String threadInfo() {
        Thread t = Thread.currentThread();
        return String.format("name=%s, virtual=%b, id=%d",
                t.getName(), t.isVirtual(), t.threadId());
    }
}
