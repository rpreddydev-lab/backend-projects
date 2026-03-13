package com.virtualthreads.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class PinningDemoServiceTest {

    @Autowired PinningDemoService service;

    @BeforeEach
    void reset() {
        service.resetSums();
    }

    // ── Safe lock (ReentrantLock) ─────────────────────────────────────────

    @Test
    void addSafe_singleThread_accumulates() {
        assertThat(service.addSafe(10)).isEqualTo(10);
        assertThat(service.addSafe(5)).isEqualTo(15);
        assertThat(service.getSafeSum()).isEqualTo(15);
    }

    @Test
    void addSafe_concurrent_noDataLoss() throws InterruptedException {
        int threads = 50;
        CountDownLatch latch = new CountDownLatch(threads);

        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                exec.submit(() -> {
                    service.addSafe(1);
                    latch.countDown();
                });
            }
            latch.await(15, TimeUnit.SECONDS);
        }

        assertThat(service.getSafeSum()).isEqualTo(threads);
    }

    // ── Pinned lock (synchronized) ────────────────────────────────────────

    @Test
    void addPinned_singleThread_accumulates() {
        assertThat(service.addPinned(3)).isEqualTo(3);
        assertThat(service.addPinned(7)).isEqualTo(10);
        assertThat(service.getPinnedSum()).isEqualTo(10);
    }

    @Test
    void addPinned_concurrent_noDataLoss() throws InterruptedException {
        int threads = 20;
        CountDownLatch latch = new CountDownLatch(threads);

        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                exec.submit(() -> {
                    service.addPinned(1);
                    latch.countDown();
                });
            }
            latch.await(15, TimeUnit.SECONDS);
        }

        assertThat(service.getPinnedSum()).isEqualTo(threads);
    }

    // ── ScopedValue ───────────────────────────────────────────────────────

    @Test
    void runWithRequestId_bindsValue() throws Exception {
        String result = service.runWithRequestId("req-abc", () ->
                "id=" + service.currentRequestId()
        );
        assertThat(result).isEqualTo("id=req-abc");
    }

    @Test
    void currentRequestId_outsideScope_returnsUnbound() {
        assertThat(service.currentRequestId()).isEqualTo("<unbound>");
    }

    @Test
    void runWithRequestId_nestedScopes_innerOverridesOuter() throws Exception {
        // ThreadLocal: inner.set("inner") overrides outer's "outer"
        // When inner's finally runs remove(), the ThreadLocal is cleared.
        // The outer callable sees "inner" during inner's execution.
        String[] innerSeen = new String[1];
        service.runWithRequestId("outer", () -> {
            service.runWithRequestId("inner", () -> {
                innerSeen[0] = service.currentRequestId();
                return innerSeen[0];
            });
            // After inner's remove(), ThreadLocal is now unbound in this thread
            return service.currentRequestId();
        });
        assertThat(innerSeen[0]).isEqualTo("inner");
    }

    // ── resetSums ─────────────────────────────────────────────────────────

    @Test
    void resetSums_clearsCounters() {
        service.addSafe(42);
        service.addPinned(42);
        service.resetSums();
        assertThat(service.getSafeSum()).isEqualTo(0);
        assertThat(service.getPinnedSum()).isEqualTo(0);
    }
}
