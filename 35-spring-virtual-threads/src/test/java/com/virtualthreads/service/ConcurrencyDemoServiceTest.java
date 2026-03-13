package com.virtualthreads.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class ConcurrencyDemoServiceTest {

    @Autowired ConcurrencyDemoService service;

    @BeforeEach
    void reset() {
        service.resetCounter();
    }

    // ── ReentrantLock counter ─────────────────────────────────────────────

    @Test
    void incrementWithLock_singleThread() {
        assertThat(service.incrementWithLock()).isEqualTo(1);
        assertThat(service.incrementWithLock()).isEqualTo(2);
        assertThat(service.getCounter()).isEqualTo(2);
    }

    @Test
    void incrementWithLock_concurrent_noRaceCondition() throws InterruptedException {
        int threads = 50;
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            List<java.util.concurrent.Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> service.incrementWithLock()));
            }
            for (var f : futures) {
                try { f.get(); } catch (Exception ignored) {}
            }
        }
        assertThat(service.getCounter()).isEqualTo(threads);
    }

    // ── StructuredTaskScope: runAllOrFail ────────────────────────────────

    @Test
    void runAllOrFail_allSucceed_returnsAllResults() throws Exception {
        List<Callable<String>> tasks = List.of(
                () -> "alpha",
                () -> "beta",
                () -> "gamma"
        );

        List<String> results = service.runAllOrFail(tasks);

        assertThat(results).containsExactly("alpha", "beta", "gamma");
    }

    @Test
    void runAllOrFail_oneFails_throws() {
        List<Callable<String>> tasks = List.of(
                () -> "ok",
                () -> { throw new RuntimeException("boom"); }
        );

        assertThatThrownBy(() -> service.runAllOrFail(tasks))
                .isInstanceOf(Exception.class);
    }

    // ── StructuredTaskScope: firstSuccess ────────────────────────────────

    @Test
    void firstSuccess_returnsFirstCompletedResult() throws Exception {
        List<Callable<String>> tasks = List.of(
                () -> { Thread.sleep(200); return "slow"; },
                () -> "fast"
        );

        String result = service.firstSuccess(tasks);
        assertThat(result).isEqualTo("fast");
    }

    @Test
    void firstSuccess_allSucceed_returnsOneResult() throws Exception {
        List<Callable<String>> tasks = List.of(
                () -> "result-A",
                () -> { Thread.sleep(50); return "result-B"; }
        );

        String result = service.firstSuccess(tasks);
        assertThat(result).isNotNull().startsWith("result-");
    }

    // ── Fan-out: virtual vs platform ─────────────────────────────────────

    @Test
    void fanOutVirtualThreads_completesAllTasks() throws InterruptedException {
        long ms = service.fanOutVirtualThreads(50, 20);
        // 50 tasks × 20 ms sleep; virtual threads run concurrently → should finish < 50 * 20 ms
        assertThat(ms).isLessThan(50L * 20);
    }

    @Test
    void fanOutPlatformThreads_completesAllTasks() throws InterruptedException {
        long ms = service.fanOutPlatformThreads(50, 20);
        assertThat(ms).isGreaterThan(0);
    }

    // ── threadInfo ────────────────────────────────────────────────────────

    @Test
    void threadInfo_containsVirtualFlag() {
        String info = ConcurrencyDemoService.threadInfo();
        assertThat(info).contains("virtual=");
    }
}
