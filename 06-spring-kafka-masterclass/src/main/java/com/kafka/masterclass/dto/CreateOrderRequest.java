package com.kafka.masterclass.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * REST request body for creating an order.
 * Decoupled from the internal OrderEvent domain model.
 */
public class CreateOrderRequest {

    @NotBlank(message = "customerId is required")
    private String customerId;

    @NotBlank(message = "productId is required")
    private String productId;

    @Positive(message = "quantity must be positive")
    private int quantity;

    @Positive(message = "price must be positive")
    private double price;

    private String region;

    public String getCustomerId()          { return customerId; }
    public void   setCustomerId(String v)  { this.customerId = v; }
    public String getProductId()           { return productId; }
    public void   setProductId(String v)   { this.productId = v; }
    public int    getQuantity()            { return quantity; }
    public void   setQuantity(int v)       { this.quantity = v; }
    public double getPrice()               { return price; }
    public void   setPrice(double v)       { this.price = v; }
    public String getRegion()              { return region; }
    public void   setRegion(String v)      { this.region = v; }
}
