package com.mongodb.dto;

import java.math.BigDecimal;

/**
 * Result DTO for the category sales aggregation pipeline.
 * Mapped from the $group stage output.
 */
public class CategorySalesResult {

    private String categoryCode;
    private long totalProducts;
    private BigDecimal totalStockValue;
    private double averagePrice;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;

    public CategorySalesResult() {}

    public String getCategoryCode()        { return categoryCode; }
    public long getTotalProducts()         { return totalProducts; }
    public BigDecimal getTotalStockValue() { return totalStockValue; }
    public double getAveragePrice()        { return averagePrice; }
    public BigDecimal getMinPrice()        { return minPrice; }
    public BigDecimal getMaxPrice()        { return maxPrice; }

    public void setCategoryCode(String c)        { this.categoryCode = c; }
    public void setTotalProducts(long n)         { this.totalProducts = n; }
    public void setTotalStockValue(BigDecimal v) { this.totalStockValue = v; }
    public void setAveragePrice(double avg)      { this.averagePrice = avg; }
    public void setMinPrice(BigDecimal min)      { this.minPrice = min; }
    public void setMaxPrice(BigDecimal max)      { this.maxPrice = max; }
}
