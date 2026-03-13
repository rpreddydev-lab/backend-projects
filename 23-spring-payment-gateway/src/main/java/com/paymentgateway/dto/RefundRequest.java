package com.paymentgateway.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record RefundRequest(
    @NotBlank
    String paymentId,

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = 15, fraction = 4)
    BigDecimal amount,

    @Size(max = 500)
    String reason
) {}
