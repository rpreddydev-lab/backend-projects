package com.smsmaster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request to verify an OTP code.
 */
public record OtpVerifyRequest(
    @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{6,14}$", message = "must be E.164 format")
    String to,

    @NotBlank @Size(min = 4, max = 10)
    String code
) {}
