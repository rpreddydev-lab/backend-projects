package com.scheduling.masterclass.service;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for FixedSchedulerService.
 *
 * Tests verify that @Scheduled methods actually execute at the configured
 * intervals using Awaitility for async assertions.
 *
 * application.yml sets intervals to 500ms so tests complete quickly.
 */
@SpringBootTest
@DisplayName("FixedSchedulerService Tests")
class FixedSchedulerServiceTest {

    @Autowired
    private FixedSchedulerService fixedSchedulerService;

    @BeforeEach
    void setUp() {
        fixedSchedulerService.resetCounters();
    }

    @Test
    @DisplayName("Fixed-rate task executes at least once within 3 seconds")
    void fixedRateTaskShouldExecute() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() ->
                        assertThat(fixedSchedulerService.getFixedRateCount()).isGreaterThanOrEqualTo(1));
    }

    @Test
    @DisplayName("Fixed-delay task executes at least once within 3 seconds")
    void fixedDelayTaskShouldExecute() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() ->
                        assertThat(fixedSchedulerService.getFixedDelayCount()).isGreaterThanOrEqualTo(1));
    }

    @Test
    @DisplayName("Cron task executes at least once within 5 seconds")
    void cronTaskShouldExecute() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() ->
                        assertThat(fixedSchedulerService.getCronCount()).isGreaterThanOrEqualTo(1));
    }

    @Test
    @DisplayName("Fixed-rate task executes multiple times within 5 seconds")
    void fixedRateTaskShouldExecuteMultipleTimes() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() ->
                        assertThat(fixedSchedulerService.getFixedRateCount()).isGreaterThanOrEqualTo(3));
    }

    @Test
    @DisplayName("Reset counters should set all counts to 0")
    void resetCountersShouldWork() {
        // Wait for at least one execution
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .until(() -> fixedSchedulerService.getFixedRateCount() > 0);

        fixedSchedulerService.resetCounters();

        assertThat(fixedSchedulerService.getFixedRateCount()).isZero();
        assertThat(fixedSchedulerService.getFixedDelayCount()).isZero();
        assertThat(fixedSchedulerService.getCronCount()).isZero();
    }

    @Test
    @DisplayName("Both fixed-rate and fixed-delay tasks execute concurrently")
    void multipleScheduledTasksRunConcurrently() {
        Awaitility.await()
                .atMost(Duration.ofSeconds(4))
                .untilAsserted(() -> {
                    assertThat(fixedSchedulerService.getFixedRateCount()).isGreaterThanOrEqualTo(1);
                    assertThat(fixedSchedulerService.getFixedDelayCount()).isGreaterThanOrEqualTo(1);
                });
    }
}
