package com.mongodb.dto;

/**
 * Request DTO for creating a product.
 */
public class CreateProductRequest {

    private String name;
    private String description;
    private String sku;
    private java.math.BigDecimal price;
    private int stock;
    private String categoryName;
    private String categoryCode;

    public String getName()         { return name; }
    public String getDescription()  { return description; }
    public String getSku()          { return sku; }
    public java.math.BigDecimal getPrice() { return price; }
    public int getStock()           { return stock; }
    public String getCategoryName() { return categoryName; }
    public String getCategoryCode() { return categoryCode; }

    public void setName(String name)                 { this.name = name; }
    public void setDescription(String description)   { this.description = description; }
    public void setSku(String sku)                   { this.sku = sku; }
    public void setPrice(java.math.BigDecimal price) { this.price = price; }
    public void setStock(int stock)                  { this.stock = stock; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
}
