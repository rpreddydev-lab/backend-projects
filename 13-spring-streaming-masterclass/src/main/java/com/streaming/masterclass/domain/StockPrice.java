package com.streaming.masterclass.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Value object representing a live stock price tick.
 * Produced by StockPriceService as a hot stream (not persisted).
 *
 * Demonstrates: Flux.interval-based live data generation for SSE + RSocket streaming.
 */
public class StockPrice {

    private String symbol;
    private BigDecimal price;
    private BigDecimal change;
    private double changePercent;
    private long volume;
    private Instant timestamp;

    public StockPrice() {}

    public StockPrice(String symbol, BigDecimal price, BigDecimal change,
                      double changePercent, long volume) {
        this.symbol = symbol;
        this.price = price;
        this.change = change;
        this.changePercent = changePercent;
        this.volume = volume;
        this.timestamp = Instant.now();
    }

    // Getters & Setters
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getChange() { return change; }
    public void setChange(BigDecimal change) { this.change = change; }

    public double getChangePercent() { return changePercent; }
    public void setChangePercent(double changePercent) { this.changePercent = changePercent; }

    public long getVolume() { return volume; }
    public void setVolume(long volume) { this.volume = volume; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
