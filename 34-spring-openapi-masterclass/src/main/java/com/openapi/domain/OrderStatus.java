package com.openapi.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Lifecycle states for an Order.
 *
 * The @Schema annotation on the enum documents the allowed values and
 * provides descriptions for each — these appear in the Swagger UI model panel.
 */
@Schema(description = "Current lifecycle state of an order",
        enumAsRef = true)
public enum OrderStatus {

    @Schema(description = "Order received but not yet confirmed")
    PENDING,

    @Schema(description = "Order confirmed and being prepared")
    CONFIRMED,

    @Schema(description = "Order has been handed to the courier")
    SHIPPED,

    @Schema(description = "Order successfully delivered to the customer")
    DELIVERED,

    @Schema(description = "Order was cancelled before delivery")
    CANCELLED
}
