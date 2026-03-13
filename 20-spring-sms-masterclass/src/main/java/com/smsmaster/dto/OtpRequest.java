package com.smsmaster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request to send an OTP to a phone number.
 */
public record OtpRequest(
    @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{6,14}$", message = "must be E.164 format")
    String to,

    String correlationId
) {}
