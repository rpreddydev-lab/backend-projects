package com.ddd.adapter.in.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** Request DTO for adding an item to an order. */
public record AddItemRequest(
        @NotBlank String productId,
        @NotBlank String productName,
        @Min(1)   int quantity,
        @NotNull @Positive BigDecimal unitPrice,
        @NotBlank String currency
) {}
