package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.StockPrice;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stock price streaming service.
 *
 * Demonstrates:
 *  - Flux.interval() for periodic emissions
 *  - share() operator for multicasting a single upstream to multiple subscribers
 *  - map/filter operators on infinite streams
 *  - Backpressure: onBackpressureDrop / onBackpressureLatest
 */
@Service
public class StockPriceService {

    private static final List<String> SYMBOLS = List.of(
            "AAPL", "GOOGL", "MSFT", "AMZN", "TSLA", "META", "NVDA", "NFLX"
    );

    private final Map<String, BigDecimal> basePrices = new ConcurrentHashMap<>(Map.of(
            "AAPL",  new BigDecimal("175.50"),
            "GOOGL", new BigDecimal("140.25"),
            "MSFT",  new BigDecimal("380.00"),
            "AMZN",  new BigDecimal("185.75"),
            "TSLA",  new BigDecimal("250.00"),
            "META",  new BigDecimal("490.00"),
            "NVDA",  new BigDecimal("875.00"),
            "NFLX",  new BigDecimal("620.00")
    ));

    private final Random random = new Random();

    /**
     * Returns a hot Flux that emits a StockPrice for EVERY symbol every tick.
     * Uses Flux.interval + flatMap to create one event per symbol per interval.
     * share() makes it a hot, multicasted stream.
     */
    public Flux<StockPrice> streamAllPrices(Duration interval) {
        return Flux.interval(interval)
                .flatMap(tick -> Flux.fromIterable(SYMBOLS).map(this::generatePrice))
                .share();
    }

    /**
     * Returns a Flux for a specific symbol only.
     * Demonstrates: filter on a shared hot stream.
     */
    public Flux<StockPrice> streamSymbol(String symbol, Duration interval) {
        return Flux.interval(interval)
                .map(tick -> generatePrice(symbol))
                .onBackpressureDrop(); // drop if consumer is slow
    }

    /**
     * Returns the latest price snapshot for all symbols as a cold Flux.
     */
    public Flux<StockPrice> getCurrentPrices() {
        return Flux.fromIterable(SYMBOLS)
                .map(this::generatePrice);
    }

    /**
     * Simulates a price with random walk (+/-2%).
     */
    private StockPrice generatePrice(String symbol) {
        BigDecimal base = basePrices.getOrDefault(symbol, BigDecimal.TEN);
        double delta = (random.nextDouble() * 4.0 - 2.0); // -2% to +2%
        BigDecimal newPrice = base.multiply(BigDecimal.valueOf(1 + delta / 100))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal change = newPrice.subtract(base).setScale(2, RoundingMode.HALF_UP);
        double changePct = change.doubleValue() / base.doubleValue() * 100;
        long volume = 1000L + random.nextInt(50000);

        basePrices.put(symbol, newPrice);
        return new StockPrice(symbol, newPrice, change, changePct, volume);
    }

    public List<String> getSymbols() {
        return SYMBOLS;
    }
}
