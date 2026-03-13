package com.cqrs.application.command;

import com.cqrs.cqrs.Command;
import jakarta.validation.constraints.NotBlank;

/** Intent to cancel an order (valid from PENDING or CONFIRMED). */
public class CancelOrderCommand implements Command {

    @NotBlank private final String orderId;
    private final String reason;

    public CancelOrderCommand(String orderId, String reason) {
        this.orderId = orderId;
        this.reason  = reason;
    }

    public String getOrderId() { return orderId; }
    public String getReason()  { return reason; }
}
