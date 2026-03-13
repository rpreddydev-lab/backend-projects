package com.testing.dto;

import jakarta.validation.constraints.*;

public record OrderItemRequest(
        @NotNull Long productId,
        @Min(1) int quantity
) {}
