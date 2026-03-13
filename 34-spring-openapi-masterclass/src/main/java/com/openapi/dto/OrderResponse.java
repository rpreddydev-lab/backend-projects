package com.openapi.dto;

import com.openapi.domain.Order;
import com.openapi.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Order response DTO.
 */
@Schema(description = "Order details returned from the API")
public class OrderResponse {

    @Schema(description = "Unique order identifier", example = "42")
    private Long id;

    @Schema(description = "System-generated order reference", example = "ORD-2024-00042")
    private String orderNumber;

    @Schema(description = "Customer name", example = "Alice Smith")
    private String customerName;

    @Schema(description = "Customer email", example = "alice@example.com")
    private String customerEmail;

    @Schema(description = "Order status")
    private OrderStatus status;

    @Schema(description = "Total order value in USD", example = "149.97")
    private BigDecimal totalAmount;

    @Schema(description = "Line items")
    private List<OrderItemResponse> items;

    @Schema(description = "When the order was placed")
    private Instant createdAt;

    public OrderResponse() {}

    public static OrderResponse from(Order o) {
        OrderResponse r = new OrderResponse();
        r.id            = o.getId();
        r.orderNumber   = o.getOrderNumber();
        r.customerName  = o.getCustomerName();
        r.customerEmail = o.getCustomerEmail();
        r.status        = o.getStatus();
        r.totalAmount   = o.getTotalAmount();
        r.createdAt     = o.getCreatedAt();
        r.items = o.getItems().stream()
                .map(OrderItemResponse::from)
                .collect(Collectors.toList());
        return r;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNumber() { return orderNumber; }
    public void setOrderNumber(String orderNumber) { this.orderNumber = orderNumber; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public List<OrderItemResponse> getItems() { return items; }
    public void setItems(List<OrderItemResponse> items) { this.items = items; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
