package com.microservices.inventoryservice.dto;

public class InventoryResponse {
    private String productCode;
    private String productName;
    private Integer availableQuantity;
    private boolean inStock;
    private String message;

    public String getProductCode()             { return productCode; }
    public void setProductCode(String v)       { this.productCode = v; }
    public String getProductName()             { return productName; }
    public void setProductName(String v)       { this.productName = v; }
    public Integer getAvailableQuantity()      { return availableQuantity; }
    public void setAvailableQuantity(Integer v){ this.availableQuantity = v; }
    public boolean isInStock()                 { return inStock; }
    public void setInStock(boolean v)          { this.inStock = v; }
    public String getMessage()                 { return message; }
    public void setMessage(String v)           { this.message = v; }
}
