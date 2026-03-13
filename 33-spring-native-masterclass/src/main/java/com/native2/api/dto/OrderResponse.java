package com.native2.api.dto;

import com.native2.domain.Order;
import com.native2.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Read-only DTO returned from order endpoints.
 */
public class OrderResponse {

    private Long id;
    private String customerName;
    private String customerEmail;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private List<OrderItemResponse> items;
    private Instant createdAt;

    public OrderResponse() {}

    public static OrderResponse from(Order order) {
        OrderResponse dto = new OrderResponse();
        dto.id            = order.getId();
        dto.customerName  = order.getCustomerName();
        dto.customerEmail = order.getCustomerEmail();
        dto.status        = order.getStatus();
        dto.totalAmount   = order.getTotalAmount();
        dto.createdAt     = order.getCreatedAt();
        if (order.getItems() != null) {
            dto.items = order.getItems().stream()
                    .map(OrderItemResponse::from)
                    .collect(Collectors.toList());
        }
        return dto;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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
