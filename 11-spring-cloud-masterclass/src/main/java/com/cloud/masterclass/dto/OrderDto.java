package com.cloud.masterclass.dto;

import com.cloud.masterclass.model.OrderStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Data Transfer Objects for the Order resource.
 *
 * <p>Using inner static classes to group all order DTOs in one file — a clean
 * pattern that avoids DTO proliferation across many small files.
 */
public final class OrderDto {

    private OrderDto() {}

    // ---------------------------------------------------------------
    // Request DTO — used when creating a new order (POST /api/orders)
    // ---------------------------------------------------------------

    public static final class CreateRequest {

        @NotBlank(message = "Customer ID is required")
        private String customerId;

        @NotBlank(message = "Customer email is required")
        @Email(message = "Invalid email format")
        private String customerEmail;

        @NotBlank(message = "Product name is required")
        @Size(max = 100)
        private String productName;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 1000, message = "Quantity cannot exceed 1000")
        private Integer quantity;

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.01", message = "Unit price must be positive")
        private BigDecimal unitPrice;

        // Getters & Setters
        public String getCustomerId()           { return customerId; }
        public void setCustomerId(String v)     { this.customerId = v; }
        public String getCustomerEmail()        { return customerEmail; }
        public void setCustomerEmail(String v)  { this.customerEmail = v; }
        public String getProductName()          { return productName; }
        public void setProductName(String v)    { this.productName = v; }
        public Integer getQuantity()            { return quantity; }
        public void setQuantity(Integer v)      { this.quantity = v; }
        public BigDecimal getUnitPrice()        { return unitPrice; }
        public void setUnitPrice(BigDecimal v)  { this.unitPrice = v; }
    }

    // ---------------------------------------------------------------
    // Update Request DTO — used for status updates (PATCH /api/orders/{ref}/status)
    // ---------------------------------------------------------------

    public static final class UpdateStatusRequest {

        @NotNull(message = "Status is required")
        private OrderStatus status;

        public OrderStatus getStatus()          { return status; }
        public void setStatus(OrderStatus v)    { this.status = v; }
    }

    // ---------------------------------------------------------------
    // Response DTO — returned to clients
    // ---------------------------------------------------------------

    public static final class Response {
        private Long id;
        private String orderReference;
        private String customerId;
        private String customerEmail;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalAmount;
        private String invoiceS3Key;
        /** Presigned URL for direct S3 download — valid for 15 minutes */
        private String invoiceDownloadUrl;
        private OrderStatus status;
        private Instant createdAt;
        private Instant updatedAt;

        // Builder
        public static Builder builder() { return new Builder(); }

        public static final class Builder {
            private Long id;
            private String orderReference;
            private String customerId;
            private String customerEmail;
            private String productName;
            private Integer quantity;
            private BigDecimal unitPrice;
            private BigDecimal totalAmount;
            private String invoiceS3Key;
            private String invoiceDownloadUrl;
            private OrderStatus status;
            private Instant createdAt;
            private Instant updatedAt;

            public Builder id(Long v)                    { this.id = v; return this; }
            public Builder orderReference(String v)      { this.orderReference = v; return this; }
            public Builder customerId(String v)          { this.customerId = v; return this; }
            public Builder customerEmail(String v)       { this.customerEmail = v; return this; }
            public Builder productName(String v)         { this.productName = v; return this; }
            public Builder quantity(Integer v)           { this.quantity = v; return this; }
            public Builder unitPrice(BigDecimal v)       { this.unitPrice = v; return this; }
            public Builder totalAmount(BigDecimal v)     { this.totalAmount = v; return this; }
            public Builder invoiceS3Key(String v)        { this.invoiceS3Key = v; return this; }
            public Builder invoiceDownloadUrl(String v)  { this.invoiceDownloadUrl = v; return this; }
            public Builder status(OrderStatus v)         { this.status = v; return this; }
            public Builder createdAt(Instant v)          { this.createdAt = v; return this; }
            public Builder updatedAt(Instant v)          { this.updatedAt = v; return this; }
            public Response build() {
                Response r = new Response();
                r.id = id; r.orderReference = orderReference;
                r.customerId = customerId; r.customerEmail = customerEmail;
                r.productName = productName; r.quantity = quantity;
                r.unitPrice = unitPrice; r.totalAmount = totalAmount;
                r.invoiceS3Key = invoiceS3Key; r.invoiceDownloadUrl = invoiceDownloadUrl;
                r.status = status; r.createdAt = createdAt; r.updatedAt = updatedAt;
                return r;
            }
        }

        // Getters
        public Long getId()                  { return id; }
        public String getOrderReference()    { return orderReference; }
        public String getCustomerId()        { return customerId; }
        public String getCustomerEmail()     { return customerEmail; }
        public String getProductName()       { return productName; }
        public Integer getQuantity()         { return quantity; }
        public BigDecimal getUnitPrice()     { return unitPrice; }
        public BigDecimal getTotalAmount()   { return totalAmount; }
        public String getInvoiceS3Key()      { return invoiceS3Key; }
        public String getInvoiceDownloadUrl(){ return invoiceDownloadUrl; }
        public OrderStatus getStatus()       { return status; }
        public Instant getCreatedAt()        { return createdAt; }
        public Instant getUpdatedAt()        { return updatedAt; }
    }
}
