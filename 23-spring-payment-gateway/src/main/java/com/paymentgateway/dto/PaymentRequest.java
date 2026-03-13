package com.paymentgateway.dto;

import com.paymentgateway.domain.PaymentMethod;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record PaymentRequest(
    @NotNull
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @Digits(integer = 15, fraction = 4)
    BigDecimal amount,

    @NotBlank
    @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
    String currency,

    @NotBlank
    @Email
    String customerEmail,

    String customerName,

    @Pattern(regexp = "^\\+?[1-9]\\d{6,14}$", message = "Invalid phone number")
    String customerPhone,

    @Size(max = 500)
    String description,

    @NotBlank
    @Size(max = 100)
    String orderId,

    PaymentMethod paymentMethod,

    /** Idempotency key — caller-provided to prevent duplicate charges */
    @Size(max = 100)
    String idempotencyKey,

    @Size(max = 500)
    String returnUrl,

    @Size(max = 500)
    String cancelUrl
) {}
