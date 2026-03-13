package com.scheduling.masterclass.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests for AsyncTaskService.
 *
 * Verifies @Async execution, CompletableFuture results, error propagation,
 * and parallel execution behaviour.
 */
@SpringBootTest
@DisplayName("AsyncTaskService Tests")
class AsyncTaskServiceTest {

    @Autowired
    private AsyncTaskService asyncTaskService;

    @BeforeEach
    void setUp() {
        asyncTaskService.resetCounters();
    }

    // ─── Fire and Forget ─────────────────────────────────────────────────────

    @Test
    @DisplayName("fireAndForget should not block the calling thread")
    void fireAndForgetShouldNotBlock() {
        long start = System.currentTimeMillis();
        asyncTaskService.fireAndForget("test-payload");
        long elapsed = System.currentTimeMillis() - start;

        // Should return almost immediately (< 500 ms)
        assertThat(elapsed).isLessThan(500);
    }

    @Test
    @DisplayName("fireAndForget should increment task counter")
    void fireAndForgetShouldIncrementCounter() throws Exception {
        asyncTaskService.fireAndForget("payload-1");
        asyncTaskService.fireAndForget("payload-2");

        // Give async threads a moment to finish
        Thread.sleep(500);
        assertThat(asyncTaskService.getTaskCount()).isGreaterThanOrEqualTo(2);
    }

    // ─── processAsync ────────────────────────────────────────────────────────

    @Test
    @DisplayName("processAsync should return result wrapped in CompletableFuture")
    void processAsyncShouldReturnResult() throws ExecutionException, InterruptedException {
        CompletableFuture<String> future = asyncTaskService.processAsync("hello");
        String result = future.get();

        assertThat(result).containsIgnoringCase("hello");
    }

    @Test
    @DisplayName("processAsync should process multiple inputs independently")
    void processAsyncMultipleInputs() throws Exception {
        CompletableFuture<String> f1 = asyncTaskService.processAsync("alpha");
        CompletableFuture<String> f2 = asyncTaskService.processAsync("beta");
        CompletableFuture<String> f3 = asyncTaskService.processAsync("gamma");

        CompletableFuture.allOf(f1, f2, f3).get();

        assertThat(f1.get()).containsIgnoringCase("alpha");
        assertThat(f2.get()).containsIgnoringCase("beta");
        assertThat(f3.get()).containsIgnoringCase("gamma");
    }

    // ─── computeSum ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("computeSum should return correct sum")
    void computeSumShouldBeCorrect() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> result = asyncTaskService.computeSum(1, 100);
        assertThat(result.get()).isEqualTo(5050);
    }

    @Test
    @DisplayName("computeSum with single value range should return that value")
    void computeSumSingleValue() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> result = asyncTaskService.computeSum(5, 5);
        assertThat(result.get()).isEqualTo(5);
    }

    @Test
    @DisplayName("Multiple computeSum calls run in parallel")
    void computeSumRunsInParallel() throws Exception {
        long start = System.currentTimeMillis();

        List<CompletableFuture<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            futures.add(asyncTaskService.computeSum(1, 10));
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get();

        long elapsed = System.currentTimeMillis() - start;

        // All 4 tasks ran concurrently — total wall-clock time should be close to
        // a single task's duration (plus some overhead), not 4× serial time.
        assertThat(elapsed).isLessThan(3000);
    }

    // ─── failingTask ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("failingTask should return a failed CompletableFuture")
    void failingTaskShouldCompleteExceptionally() {
        CompletableFuture<String> future = asyncTaskService.failingTask("boom");

        assertThat(future).isCompletedExceptionally();
    }

    @Test
    @DisplayName("failingTask exception message should contain the input")
    void failingTaskExceptionMessageShouldContainInput() {
        CompletableFuture<String> future = asyncTaskService.failingTask("test-error");

        assertThatThrownBy(future::get)
                .isInstanceOf(ExecutionException.class)
                .cause()
                .hasMessageContaining("test-error");
    }

    @Test
    @DisplayName("failingTask should increment error counter")
    void failingTaskShouldIncrementErrorCounter() throws Exception {
        asyncTaskService.failingTask("error-input");

        // Give the async thread time to run
        Thread.sleep(300);
        assertThat(asyncTaskService.getErrorCount()).isGreaterThanOrEqualTo(1);
    }

    // ─── Counter ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("resetCounters should clear task and error counts")
    void resetCountersShouldWork() throws Exception {
        asyncTaskService.processAsync("x").get();
        asyncTaskService.resetCounters();

        assertThat(asyncTaskService.getTaskCount()).isZero();
        assertThat(asyncTaskService.getErrorCount()).isZero();
    }
}
