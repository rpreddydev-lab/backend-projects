package com.cqrs.application.command;

import com.cqrs.cqrs.Command;
import jakarta.validation.constraints.NotBlank;

/** Intent to move an order from PENDING → CONFIRMED. */
public class ConfirmOrderCommand implements Command {

    @NotBlank private final String orderId;

    public ConfirmOrderCommand(String orderId) {
        this.orderId = orderId;
    }

    public String getOrderId() { return orderId; }
}
