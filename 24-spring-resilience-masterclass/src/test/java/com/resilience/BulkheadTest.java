package com.resilience;

import com.resilience.service.InventoryService;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the Bulkhead pattern in InventoryService.
 *
 * SemaphoreBulkhead: maxConcurrentCalls=3, maxWaitDuration=0.
 * When 4+ concurrent calls arrive, the 4th gets the fallback immediately.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class BulkheadTest {

    @Autowired InventoryService inventoryService;
    @Autowired BulkheadRegistry bulkheadRegistry;

    @BeforeEach
    void resetBulkhead() {
        // Reset bulkhead metrics
        Bulkhead bh = bulkheadRegistry.bulkhead("inventoryService");
        assertThat(bh.getBulkheadConfig().getMaxConcurrentCalls()).isEqualTo(3);
    }

    @Test
    void bulkhead_withinLimit_callsSucceed() {
        // Sequential calls — each finishes before the next, so never exceeds limit
        String r1 = inventoryService.checkStock("PROD-1");
        String r2 = inventoryService.checkStock("PROD-2");
        String r3 = inventoryService.checkStock("PROD-3");

        assertThat(List.of(r1, r2, r3)).allSatisfy(r ->
                assertThat(r).isNotNull().isNotEmpty());
    }

    @Test
    void bulkhead_whenFull_fallbackIsReturnedForExcessCalls() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(6);
        List<Future<String>> futures = new ArrayList<>();
        CyclicBarrier barrier = new CyclicBarrier(6);

        // Fire 6 calls simultaneously — only 3 can enter, rest get fallback
        for (int i = 0; i < 6; i++) {
            final String productId = "PROD-" + i;
            futures.add(executor.submit(() -> {
                barrier.await(); // synchronise start
                return inventoryService.checkStock(productId);
            }));
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        List<String> results = new ArrayList<>();
        for (Future<String> f : futures) {
            try {
                results.add(f.get());
            } catch (ExecutionException e) {
                results.add("ERROR: " + e.getMessage());
            }
        }

        // Some should be real results, some should be fallbacks — all non-null
        assertThat(results).hasSize(6);
        assertThat(results).allSatisfy(r -> assertThat(r).isNotNull());

        long fallbacks = results.stream()
                .filter(r -> r.startsWith("BULKHEAD_FALLBACK"))
                .count();
        // At least some calls should have hit the fallback
        assertThat(fallbacks).isGreaterThanOrEqualTo(1);
    }

    @Test
    void bulkhead_configuration_isCorrect() {
        Bulkhead bh = bulkheadRegistry.bulkhead("inventoryService");
        assertThat(bh.getBulkheadConfig().getMaxConcurrentCalls()).isEqualTo(3);
        assertThat(bh.getBulkheadConfig().getMaxWaitDuration()).isZero();
    }
}
