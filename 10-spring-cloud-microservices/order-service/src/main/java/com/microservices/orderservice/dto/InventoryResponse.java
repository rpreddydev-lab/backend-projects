package com.microservices.orderservice.dto;

/**
 * DTO returned by inventory-service's check/reserve endpoints.
 */
public class InventoryResponse {

    private String productCode;
    private String productName;
    private Integer availableQuantity;
    private boolean inStock;
    private String message;

    public InventoryResponse() {}

    public static InventoryResponse unavailable(String productCode, String reason) {
        InventoryResponse r = new InventoryResponse();
        r.productCode = productCode;
        r.inStock = false;
        r.availableQuantity = 0;
        r.message = reason;
        return r;
    }

    public String getProductCode()       { return productCode; }
    public void setProductCode(String v) { this.productCode = v; }
    public String getProductName()       { return productName; }
    public void setProductName(String v) { this.productName = v; }
    public Integer getAvailableQuantity() { return availableQuantity; }
    public void setAvailableQuantity(Integer v) { this.availableQuantity = v; }
    public boolean isInStock()           { return inStock; }
    public void setInStock(boolean v)    { this.inStock = v; }
    public String getMessage()           { return message; }
    public void setMessage(String v)     { this.message = v; }
}
