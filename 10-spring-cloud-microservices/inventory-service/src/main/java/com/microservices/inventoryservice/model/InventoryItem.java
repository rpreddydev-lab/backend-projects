package com.microservices.inventoryservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "inventory", indexes = {
    @Index(name = "idx_inventory_product_code", columnList = "product_code", unique = true)
})
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_code", nullable = false, unique = true)
    private String productCode;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "available_quantity", nullable = false)
    private Integer availableQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private Integer reservedQuantity = 0;

    @Version
    private Long version; // Optimistic locking — prevents over-reservation under concurrent load

    public Long getId()                        { return id; }
    public String getProductCode()             { return productCode; }
    public void setProductCode(String v)       { this.productCode = v; }
    public String getProductName()             { return productName; }
    public void setProductName(String v)       { this.productName = v; }
    public Integer getAvailableQuantity()      { return availableQuantity; }
    public void setAvailableQuantity(Integer v){ this.availableQuantity = v; }
    public Integer getReservedQuantity()       { return reservedQuantity; }
    public void setReservedQuantity(Integer v) { this.reservedQuantity = v; }
    public Long getVersion()                   { return version; }
}
