package com.virtualthreads.api;

import com.virtualthreads.service.AsyncDemoService;
import com.virtualthreads.service.ConcurrencyDemoService;
import com.virtualthreads.service.PinningDemoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST endpoints that expose concurrency demo capabilities.
 */
@RestController
@RequestMapping("/api/concurrency")
public class ConcurrencyController {

    private final ConcurrencyDemoService concurrencyDemoService;
    private final AsyncDemoService       asyncDemoService;
    private final PinningDemoService     pinningDemoService;

    public ConcurrencyController(ConcurrencyDemoService concurrencyDemoService,
                                 AsyncDemoService       asyncDemoService,
                                 PinningDemoService     pinningDemoService) {
        this.concurrencyDemoService = concurrencyDemoService;
        this.asyncDemoService       = asyncDemoService;
        this.pinningDemoService     = pinningDemoService;
    }

    // ── Virtual vs Platform threads ───────────────────────────────────────

    /**
     * Run {@code count} tasks on virtual threads and return wall-clock time (ms).
     *
     * Example: {@code GET /api/concurrency/virtual?count=200}
     */
    @GetMapping("/virtual")
    public Map<String, Object> virtualThreads(
            @RequestParam(defaultValue = "100") int count,
            @RequestParam(defaultValue = "20")  int delayMs) throws InterruptedException {
        long elapsed = concurrencyDemoService.fanOutVirtualThreads(count, delayMs);
        return Map.of("threadType", "virtual", "taskCount", count,
                      "delayMs", delayMs, "elapsedMs", elapsed);
    }

    /**
     * Run {@code count} tasks on a fixed platform thread pool and return timing.
     *
     * Example: {@code GET /api/concurrency/platform?count=200}
     */
    @GetMapping("/platform")
    public Map<String, Object> platformThreads(
            @RequestParam(defaultValue = "100") int count,
            @RequestParam(defaultValue = "20")  int delayMs) throws InterruptedException {
        long elapsed = concurrencyDemoService.fanOutPlatformThreads(count, delayMs);
        return Map.of("threadType", "platform", "taskCount", count,
                      "delayMs", delayMs, "elapsedMs", elapsed);
    }

    // ── @Async ────────────────────────────────────────────────────────────

    /**
     * Fire {@code count} {@code @Async} tasks (each sleeping {@code delayMs} ms)
     * in parallel and collect all results.
     *
     * Example: {@code GET /api/concurrency/async?count=10&delayMs=50}
     */
    @GetMapping("/async")
    public ResponseEntity<List<String>> async(
            @RequestParam(defaultValue = "10")  int  count,
            @RequestParam(defaultValue = "50")  long delayMs) {

        List<CompletableFuture<String>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            futures.add(asyncDemoService.asyncTask("task-" + i, delayMs));
        }
        CompletableFuture<Void> allDone =
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        List<String> results = allDone
                .thenApply(v -> futures.stream().map(CompletableFuture::join).toList())
                .join();
        return ResponseEntity.ok(results);
    }

    /**
     * Returns the thread identity of the current request handler.
     *
     * Example: {@code GET /api/concurrency/thread-info}
     */
    @GetMapping("/thread-info")
    public Map<String, Object> threadInfo() {
        Thread t = Thread.currentThread();
        return Map.of(
                "name",    t.getName(),
                "virtual", t.isVirtual(),
                "id",      t.threadId(),
                "daemon",  t.isDaemon()
        );
    }

    // ── Pinning demo ──────────────────────────────────────────────────────

    /**
     * Demonstrates safe lock usage (ReentrantLock).
     *
     * Example: {@code GET /api/concurrency/lock/safe?value=5}
     */
    @GetMapping("/lock/safe")
    public Map<String, Object> safeLock(@RequestParam(defaultValue = "1") long value) {
        long result = pinningDemoService.addSafe(value);
        return Map.of("strategy", "ReentrantLock (no pinning)", "sum", result);
    }

    /**
     * Demonstrates pinned lock usage (synchronized — kept for illustration).
     *
     * Example: {@code GET /api/concurrency/lock/pinned?value=5}
     */
    @GetMapping("/lock/pinned")
    public Map<String, Object> pinnedLock(@RequestParam(defaultValue = "1") long value) {
        long result = pinningDemoService.addPinned(value);
        return Map.of("strategy", "synchronized (may pin carrier)", "sum", result);
    }

    /** Reset internal counters used by the pinning demo. */
    @PostMapping("/lock/reset")
    public ResponseEntity<Void> resetSums() {
        pinningDemoService.resetSums();
        return ResponseEntity.noContent().build();
    }

    // ── ThreadLocal demo ──────────────────────────────────────────────────

    /**
     * Demonstrates {@link ThreadLocal} context propagation with virtual threads.
     *
     * Example: {@code GET /api/concurrency/thread-local?requestId=abc-123}
     */
    @GetMapping("/thread-local")
    public Map<String, Object> threadLocal(
            @RequestParam(defaultValue = "demo-request-id") String requestId) throws Exception {

        String result = pinningDemoService.runWithRequestId(requestId,
                () -> "Processed with requestId=" + pinningDemoService.currentRequestId()
                        + " on thread=" + Thread.currentThread().getName());

        return Map.of(
                "requestId",     requestId,
                "result",        result,
                "threadName",    Thread.currentThread().getName(),
                "virtualThread", Thread.currentThread().isVirtual()
        );
    }
}
