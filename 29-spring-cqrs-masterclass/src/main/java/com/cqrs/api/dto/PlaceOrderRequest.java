package com.cqrs.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.util.List;

/** Request body for POST /commands/orders */
public class PlaceOrderRequest {

    @NotBlank
    private String customerId;

    @Email @NotBlank
    private String customerEmail;

    @NotEmpty
    private List<OrderItemDto> items;

    public String getCustomerId()          { return customerId; }
    public String getCustomerEmail()       { return customerEmail; }
    public List<OrderItemDto> getItems()   { return items; }

    public void setCustomerId(String v)         { this.customerId = v; }
    public void setCustomerEmail(String v)      { this.customerEmail = v; }
    public void setItems(List<OrderItemDto> v)  { this.items = v; }

    public static class OrderItemDto {
        @NotBlank private String productId;
        @NotBlank private String productName;
        private int quantity = 1;
        private BigDecimal unitPrice;

        public String getProductId()       { return productId; }
        public String getProductName()     { return productName; }
        public int getQuantity()           { return quantity; }
        public BigDecimal getUnitPrice()   { return unitPrice; }

        public void setProductId(String v)     { this.productId = v; }
        public void setProductName(String v)   { this.productName = v; }
        public void setQuantity(int v)         { this.quantity = v; }
        public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }
    }
}
