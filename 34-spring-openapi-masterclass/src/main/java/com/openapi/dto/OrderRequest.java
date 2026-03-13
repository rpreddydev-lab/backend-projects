package com.openapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request body for creating a new order.
 */
@Schema(description = "Payload for placing a new order")
public class OrderRequest {

    @Schema(description = "Customer full name", example = "Alice Smith", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Customer name is required")
    private String customerName;

    @Schema(description = "Customer email address", example = "alice@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Email(message = "Valid email required")
    private String customerEmail;

    @Schema(description = "Items to include in the order", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<OrderItemRequest> items;

    // ── Getters / Setters ──────────────────────────────────────────────────

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public List<OrderItemRequest> getItems() { return items; }
    public void setItems(List<OrderItemRequest> items) { this.items = items; }
}
