package com.scheduling.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Async task service — demonstrates @Async with different return types.
 *
 * Demonstrates:
 *  - @Async void  — fire-and-forget
 *  - @Async CompletableFuture<T> — async with result + exception propagation
 *  - AsyncUncaughtExceptionHandler for void @Async failures
 *
 * All @Async methods run in the thread pool defined in AsyncConfig.
 */
@Service
public class AsyncTaskService {

    private static final Logger log = LoggerFactory.getLogger(AsyncTaskService.class);

    private final AtomicInteger taskCounter  = new AtomicInteger(0);
    private final AtomicInteger errorCounter = new AtomicInteger(0);

    /**
     * Fire-and-forget async task.
     * Exceptions are handled by AsyncUncaughtExceptionHandler.
     */
    @Async("taskExecutor")
    public void fireAndForget(String payload) {
        log.info("[async:void] processing '{}' on thread {}", payload,
                Thread.currentThread().getName());
        taskCounter.incrementAndGet();
        // simulate work
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        log.info("[async:void] completed '{}'", payload);
    }

    /**
     * Async task returning CompletableFuture — caller can chain .thenApply etc.
     */
    @Async("taskExecutor")
    public CompletableFuture<String> processAsync(String input) {
        log.info("[async:future] processing '{}' on thread {}", input,
                Thread.currentThread().getName());
        try {
            Thread.sleep(50);
            taskCounter.incrementAndGet();
            return CompletableFuture.completedFuture("Processed: " + input.toUpperCase());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * Async task that deliberately fails — demonstrates error handling.
     */
    @Async("taskExecutor")
    public CompletableFuture<String> failingTask(String input) {
        errorCounter.incrementAndGet();
        return CompletableFuture.failedFuture(
                new RuntimeException("Intentional failure for: " + input));
    }

    /**
     * Long-running async computation (e.g. report generation).
     */
    @Async("taskExecutor")
    public CompletableFuture<Integer> computeSum(int from, int to) {
        log.info("[async:compute] sum {}..{} on thread {}", from, to,
                Thread.currentThread().getName());
        int sum = 0;
        for (int i = from; i <= to; i++) sum += i;
        taskCounter.incrementAndGet();
        return CompletableFuture.completedFuture(sum);
    }

    public int getTaskCount()  { return taskCounter.get(); }
    public int getErrorCount() { return errorCounter.get(); }
    public void resetCounters() { taskCounter.set(0); errorCounter.set(0); }
}
