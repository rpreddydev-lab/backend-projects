package com.virtualthreads.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.*;

/**
 * Demonstrates fan-out concurrency patterns using stable Java 21 APIs
 * (no preview features required):
 *
 * <ul>
 *   <li>{@link ExecutorService#invokeAll} — all-or-nothing parallel fetch</li>
 *   <li>{@link ExecutorService#invokeAny} — hedged / first-wins race</li>
 *   <li>{@link ExecutorService#invokeAll} with timeout — deadline-bounded execution</li>
 * </ul>
 *
 * All executors use {@link Executors#newVirtualThreadPerTaskExecutor()} so every
 * forked task runs on its own virtual thread.
 */
@Service
public class StructuredConcurrencyService {

    private static final Logger log = LoggerFactory.getLogger(StructuredConcurrencyService.class);

    // ── Aggregate result record ───────────────────────────────────────────

    public record AggregateResult(String primary, String secondary, long durationMs) {}

    // ── Pattern 1: invokeAll — all-or-nothing parallel fetch ─────────────

    /**
     * Fetches two pieces of data concurrently. Both must succeed.
     * Throws if either fails.
     *
     * Maps to: "fetch user profile AND account balance in parallel"
     */
    public AggregateResult fetchBoth(Callable<String> primary,
                                     Callable<String> secondary) throws Exception {
        long start = System.currentTimeMillis();

        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures = exec.invokeAll(List.of(primary, secondary));
            // .get() re-throws if the task threw
            String p = futures.get(0).get();
            String s = futures.get(1).get();
            return new AggregateResult(p, s, System.currentTimeMillis() - start);
        }
    }

    // ── Pattern 2: invokeAny — hedged / racing requests ───────────────────

    /**
     * Races two callables; returns the first successful result.
     * The slower one is cancelled.
     *
     * Maps to: "call primary API, hedge with fallback, use whichever is faster"
     */
    public String hedgedFetch(Callable<String> primary,
                               Callable<String> fallback) throws Exception {
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            return exec.invokeAny(List.of(primary, fallback));
        }
    }

    // ── Pattern 3: invokeAll with timeout ─────────────────────────────────

    /**
     * Runs {@code task} with a deadline. If it does not complete within
     * {@code timeoutMs} milliseconds, throws {@link TimeoutException} or
     * {@link CancellationException}.
     */
    public <T> T withTimeout(Callable<T> task, long timeoutMs) throws Exception {
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = exec.invokeAll(List.of(task), timeoutMs, TimeUnit.MILLISECONDS);
            Future<T> f = futures.get(0);
            if (f.isCancelled()) {
                throw new TimeoutException("Task exceeded timeout of " + timeoutMs + " ms");
            }
            return f.get();
        }
    }
}
