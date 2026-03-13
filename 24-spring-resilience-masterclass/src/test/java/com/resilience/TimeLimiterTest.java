package com.resilience;

import com.resilience.service.ReportService;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the TimeLimiter pattern in ReportService.
 *
 * The report generation always takes 2.5s.
 * TimeLimiter timeout is 1s → always triggers fallback.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class TimeLimiterTest {

    @Autowired ReportService reportService;
    @Autowired TimeLimiterRegistry timeLimiterRegistry;

    @Test
    void timeLimiter_slowCall_returnsFallback() throws Exception {
        CompletableFuture<String> future = reportService.generateReport("sales");

        // Allow up to 3s for the future (timeout + some margin)
        String result = future.get(3, TimeUnit.SECONDS);

        // Should be the fallback (not the real report — that takes 2.5s > 1s limit)
        assertThat(result).startsWith("TIMEOUT_FALLBACK:");
        assertThat(result).contains("sales");
    }

    @Test
    void timeLimiter_combinedWithCB_returnsFallback() throws Exception {
        CompletableFuture<String> future = reportService.generateReportWithCB("monthly");

        String result = future.get(3, TimeUnit.SECONDS);

        assertThat(result).isNotNull();
        assertThat(result).contains("monthly");
    }

    @Test
    void timeLimiter_configuration_isCorrect() {
        TimeLimiter tl = timeLimiterRegistry.timeLimiter("reportService");
        assertThat(tl.getTimeLimiterConfig().getTimeoutDuration())
                .isEqualTo(Duration.ofSeconds(1));
        assertThat(tl.getTimeLimiterConfig().shouldCancelRunningFuture()).isTrue();
    }

    @Test
    void timeLimiter_multipleCalls_allReturnFallback() throws Exception {
        for (int i = 0; i < 3; i++) {
            String result = reportService.generateReport("inventory-" + i)
                    .get(3, TimeUnit.SECONDS);
            assertThat(result).startsWith("TIMEOUT_FALLBACK:");
        }
    }
}
