package com.cqrs.application.command;

import com.cqrs.cqrs.Command;
import jakarta.validation.constraints.NotBlank;

/** Intent to move an order from CONFIRMED → SHIPPED. */
public class ShipOrderCommand implements Command {

    @NotBlank private final String orderId;
    @NotBlank private final String trackingNumber;

    public ShipOrderCommand(String orderId, String trackingNumber) {
        this.orderId        = orderId;
        this.trackingNumber = trackingNumber;
    }

    public String getOrderId()        { return orderId; }
    public String getTrackingNumber() { return trackingNumber; }
}
