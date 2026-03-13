package com.testing.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Size(min = 2, max = 100) String name,
        @NotNull @DecimalMin("0.01") BigDecimal price,
        @Min(0) int stockQuantity
) {}
