package com.virtualthreads.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Demonstrates {@code @Async} methods running on virtual threads.
 *
 * <p>The {@code applicationTaskExecutor} bean in {@code VirtualThreadConfig}
 * wraps {@link java.util.concurrent.Executors#newVirtualThreadPerTaskExecutor()},
 * so every method annotated with {@code @Async} executes on a fresh virtual
 * thread.</p>
 */
@Service
public class AsyncDemoService {

    private static final Logger log = LoggerFactory.getLogger(AsyncDemoService.class);

    /**
     * Single async task that simulates I/O work.
     *
     * @param taskName  label for logging
     * @param delayMs   simulated I/O duration in milliseconds
     * @return future carrying a description of the executing thread
     */
    @Async
    public CompletableFuture<String> asyncTask(String taskName, long delayMs) {
        Thread t = Thread.currentThread();
        log.info("[{}] starting on thread={} virtual={}", taskName, t.getName(), t.isVirtual());

        try {
            // Simulate I/O (database call, HTTP request, file read …)
            TimeUnit.MILLISECONDS.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return CompletableFuture.failedFuture(e);
        }

        String result = "Task '%s' completed on thread=%s (virtual=%s)"
                .formatted(taskName, t.getName(), t.isVirtual());
        log.info("[{}] finished", taskName);
        return CompletableFuture.completedFuture(result);
    }

    /**
     * Fires N async tasks in parallel and collects all results.
     *
     * <p>Because each task lands on its own virtual thread, N can be very large
     * without exhausting OS threads. All tasks run concurrently; the method
     * blocks until the last one finishes.</p>
     *
     * @param items   list of task names
     * @param delayMs per-task simulated I/O delay
     * @return combined results in submission order
     */
    @Async
    public CompletableFuture<List<String>> parallelFetch(List<String> items, long delayMs) {
        log.info("parallelFetch: submitting {} tasks", items.size());

        List<CompletableFuture<String>> futures = items.stream()
                .map(item -> asyncTask(item, delayMs))
                .toList();

        CompletableFuture<Void> allDone = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));

        return allDone.thenApply(v ->
                futures.stream()
                        .map(CompletableFuture::join)
                        .collect(Collectors.toList()));
    }

    /**
     * Returns diagnostic information about the current thread.
     * Useful for verifying that async execution really lands on a virtual thread.
     */
    @Async
    public CompletableFuture<ThreadInfo> threadInfo() {
        Thread t = Thread.currentThread();
        return CompletableFuture.completedFuture(
                new ThreadInfo(t.getName(), t.isVirtual(), t.threadId(), t.isDaemon()));
    }

    /**
     * Immutable snapshot of a thread's identity.
     */
    public record ThreadInfo(String name, boolean virtual, long id, boolean daemon) {}
}
