package com.events.event;

/**
 * LowStockEvent — published by InventoryListener when stock for a product
 * drops below a threshold after an order is confirmed.
 *
 * Demonstrates event chaining: one listener publishes a new event that
 * other listeners can react to independently.
 */
public class LowStockEvent {

    private final String productName;
    private final int remainingStock;
    private final int threshold;

    public LowStockEvent(String productName, int remainingStock, int threshold) {
        this.productName = productName;
        this.remainingStock = remainingStock;
        this.threshold = threshold;
    }

    public String getProductName()  { return productName; }
    public int getRemainingStock()  { return remainingStock; }
    public int getThreshold()       { return threshold; }

    @Override
    public String toString() {
        return "LowStockEvent{product=" + productName + ", remaining=" + remainingStock
                + ", threshold=" + threshold + "}";
    }
}
