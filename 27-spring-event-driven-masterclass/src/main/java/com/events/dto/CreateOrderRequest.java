package com.events.dto;

import java.math.BigDecimal;

/**
 * Request DTO for creating a new order.
 */
public class CreateOrderRequest {

    private String customerEmail;
    private String productName;
    private Integer quantity;
    private BigDecimal totalAmount;

    public CreateOrderRequest() {}

    public CreateOrderRequest(String customerEmail, String productName,
                               Integer quantity, BigDecimal totalAmount) {
        this.customerEmail = customerEmail;
        this.productName = productName;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
    }

    public String getCustomerEmail()   { return customerEmail; }
    public String getProductName()     { return productName; }
    public Integer getQuantity()       { return quantity; }
    public BigDecimal getTotalAmount() { return totalAmount; }

    public void setCustomerEmail(String customerEmail)   { this.customerEmail = customerEmail; }
    public void setProductName(String productName)       { this.productName = productName; }
    public void setQuantity(Integer quantity)            { this.quantity = quantity; }
    public void setTotalAmount(BigDecimal totalAmount)   { this.totalAmount = totalAmount; }
}
