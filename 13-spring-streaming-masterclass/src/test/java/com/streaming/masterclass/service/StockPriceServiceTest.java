package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.StockPrice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for StockPriceService.
 *
 * Demonstrates:
 *  - StepVerifier.create() for testing reactive streams
 *  - StepVerifier.withVirtualTime() for time-based streams
 *  - .take(N) + .collectList() + .block() pattern
 */
class StockPriceServiceTest {

    private final StockPriceService service = new StockPriceService();

    @Test
    @DisplayName("getCurrentPrices returns one price per symbol")
    void getCurrentPrices_returnsAllSymbols() {
        List<StockPrice> prices = service.getCurrentPrices()
                .collectList()
                .block();

        assertThat(prices).hasSize(8); // 8 hardcoded symbols
        assertThat(prices).allSatisfy(p -> {
            assertThat(p.getSymbol()).isNotBlank();
            assertThat(p.getPrice()).isPositive();
        });
    }

    @Test
    @DisplayName("getCurrentPrices includes AAPL, GOOGL, MSFT")
    void getCurrentPrices_containsKnownSymbols() {
        List<String> symbols = service.getCurrentPrices()
                .map(StockPrice::getSymbol)
                .collectList()
                .block();

        assertThat(symbols).contains("AAPL", "GOOGL", "MSFT", "AMZN");
    }

    @Test
    @DisplayName("streamSymbol emits prices for known symbol")
    void streamSymbol_emitsPrices() {
        List<StockPrice> prices = service.streamSymbol("AAPL", Duration.ofMillis(10))
                .take(3)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(prices).hasSize(3);
        assertThat(prices).allSatisfy(p -> {
            assertThat(p.getSymbol()).isEqualTo("AAPL");
            assertThat(p.getPrice()).isPositive();
            assertThat(p.getTimestamp()).isNotNull();
        });
    }

    @Test
    @DisplayName("streamSymbol prices change between ticks (random walk)")
    void streamSymbol_pricesVaryOverTime() {
        List<StockPrice> prices = service.streamSymbol("TSLA", Duration.ofMillis(10))
                .take(10)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(prices).hasSize(10);
        // With 10 random samples, at least some should differ (extremely high probability)
        long distinctPrices = prices.stream()
                .map(StockPrice::getPrice)
                .distinct()
                .count();
        assertThat(distinctPrices).isGreaterThan(1);
    }

    @Test
    @DisplayName("streamAllPrices emits events for all symbols per tick")
    void streamAllPrices_emitsAllSymbols() {
        // Take first 8 events (one full tick = 8 symbols)
        List<StockPrice> prices = service.streamAllPrices(Duration.ofMillis(50))
                .take(8)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertThat(prices).hasSize(8);
    }

    @Test
    @DisplayName("StepVerifier: streamSymbol emits 3 items then verify")
    void streamSymbol_stepVerifier() {
        StepVerifier.create(
                service.streamSymbol("NVDA", Duration.ofMillis(10)).take(3)
        )
        .expectNextMatches(p -> p.getSymbol().equals("NVDA") && p.getPrice().doubleValue() > 0)
        .expectNextMatches(p -> p.getSymbol().equals("NVDA"))
        .expectNextMatches(p -> p.getPrice() != null)
        .expectComplete()
        .verify(Duration.ofSeconds(5));
    }

    @Test
    @DisplayName("getSymbols returns 8 known symbols")
    void getSymbols_returnsAll() {
        List<String> symbols = service.getSymbols();
        assertThat(symbols).hasSize(8);
        assertThat(symbols).contains("AAPL", "GOOGL", "MSFT", "AMZN",
                                      "TSLA", "META", "NVDA", "NFLX");
    }

    @Test
    @DisplayName("StepVerifier: virtualTime test for interval-based stream")
    void streamSymbol_withVirtualTime() {
        StepVerifier.withVirtualTime(
                () -> service.streamSymbol("MSFT", Duration.ofSeconds(1)).take(3)
        )
        .expectSubscription()
        .thenAwait(Duration.ofSeconds(3))
        .expectNextCount(3)
        .expectComplete()
        .verify();
    }
}
