package com.microservices.orderservice.dto;

import com.microservices.orderservice.model.OrderStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Request / Response DTOs for the Order API.
 */
public final class OrderDto {

    private OrderDto() {}

    // ── Create Request ──────────────────────────────────────────────────────
    public static class CreateRequest {
        @NotBlank(message = "customerId is required")
        private String customerId;

        @NotBlank(message = "productCode is required")
        private String productCode;

        @NotBlank(message = "productName is required")
        private String productName;

        @NotNull @Min(1)
        private Integer quantity;

        @NotNull @DecimalMin("0.01")
        private BigDecimal unitPrice;

        public String getCustomerId()        { return customerId; }
        public void setCustomerId(String v)  { this.customerId = v; }
        public String getProductCode()       { return productCode; }
        public void setProductCode(String v) { this.productCode = v; }
        public String getProductName()       { return productName; }
        public void setProductName(String v) { this.productName = v; }
        public Integer getQuantity()         { return quantity; }
        public void setQuantity(Integer v)   { this.quantity = v; }
        public BigDecimal getUnitPrice()     { return unitPrice; }
        public void setUnitPrice(BigDecimal v){ this.unitPrice = v; }
    }

    // ── Response ────────────────────────────────────────────────────────────
    public static class Response {
        private Long id;
        private String orderReference;
        private String customerId;
        private String productCode;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalAmount;
        private OrderStatus status;
        private Instant createdAt;
        private Instant updatedAt;

        public Long getId()                  { return id; }
        public void setId(Long v)            { this.id = v; }
        public String getOrderReference()    { return orderReference; }
        public void setOrderReference(String v) { this.orderReference = v; }
        public String getCustomerId()        { return customerId; }
        public void setCustomerId(String v)  { this.customerId = v; }
        public String getProductCode()       { return productCode; }
        public void setProductCode(String v) { this.productCode = v; }
        public String getProductName()       { return productName; }
        public void setProductName(String v) { this.productName = v; }
        public Integer getQuantity()         { return quantity; }
        public void setQuantity(Integer v)   { this.quantity = v; }
        public BigDecimal getUnitPrice()     { return unitPrice; }
        public void setUnitPrice(BigDecimal v){ this.unitPrice = v; }
        public BigDecimal getTotalAmount()   { return totalAmount; }
        public void setTotalAmount(BigDecimal v) { this.totalAmount = v; }
        public OrderStatus getStatus()       { return status; }
        public void setStatus(OrderStatus v) { this.status = v; }
        public Instant getCreatedAt()        { return createdAt; }
        public void setCreatedAt(Instant v)  { this.createdAt = v; }
        public Instant getUpdatedAt()        { return updatedAt; }
        public void setUpdatedAt(Instant v)  { this.updatedAt = v; }
    }
}
