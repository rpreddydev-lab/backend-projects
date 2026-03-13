package com.virtualthreads.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class StructuredConcurrencyServiceTest {

    @Autowired StructuredConcurrencyService service;

    // ── fetchBoth ─────────────────────────────────────────────────────────

    @Test
    void fetchBoth_bothSucceed_returnsAggregate() throws Exception {
        var result = service.fetchBoth(
                () -> "user-profile",
                () -> { Thread.sleep(20); return "account-balance"; }
        );

        assertThat(result.primary()).isEqualTo("user-profile");
        assertThat(result.secondary()).isEqualTo("account-balance");
        assertThat(result.durationMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void fetchBoth_secondaryFails_throwsException() {
        assertThatThrownBy(() -> service.fetchBoth(
                () -> "ok",
                () -> { throw new RuntimeException("secondary failed"); }
        )).isInstanceOf(Exception.class);
    }

    @Test
    void fetchBoth_primaryFails_throwsException() {
        assertThatThrownBy(() -> service.fetchBoth(
                () -> { throw new RuntimeException("primary failed"); },
                () -> "ok"
        )).isInstanceOf(Exception.class);
    }

    // ── hedgedFetch ───────────────────────────────────────────────────────

    @Test
    void hedgedFetch_returnsFirstSuccess() throws Exception {
        String result = service.hedgedFetch(
                () -> { Thread.sleep(100); return "primary-response"; },
                () -> "fallback-response"
        );

        // fallback is faster → should win the race
        assertThat(result).isEqualTo("fallback-response");
    }

    @Test
    void hedgedFetch_primaryFaster_returnsPrimary() throws Exception {
        String result = service.hedgedFetch(
                () -> "primary-fast",
                () -> { Thread.sleep(100); return "fallback-slow"; }
        );

        assertThat(result).isEqualTo("primary-fast");
    }

    // ── withTimeout ───────────────────────────────────────────────────────

    @Test
    void withTimeout_taskCompletesInTime_returnsResult() throws Exception {
        String result = service.withTimeout(() -> "done", 500);
        assertThat(result).isEqualTo("done");
    }

    @Test
    void withTimeout_taskExceedsTimeout_throwsException() {
        assertThatThrownBy(() -> service.withTimeout(
                () -> { Thread.sleep(5_000); return "too-slow"; },
                100
        )).isInstanceOf(Exception.class);
    }
}
