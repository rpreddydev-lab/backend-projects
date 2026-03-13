package com.cqrs.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Request body for POST /commands/orders/{id}/ship */
public class ShipOrderRequest {

    @NotBlank
    private String trackingNumber;

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String v) { this.trackingNumber = v; }
}
