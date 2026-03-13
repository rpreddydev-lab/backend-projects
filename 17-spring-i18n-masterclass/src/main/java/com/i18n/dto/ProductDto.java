package com.i18n.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * DTO for creating / updating a product.
 */
public record ProductDto(

        @NotBlank(message = "{jakarta.validation.constraints.NotBlank.message}")
        @Size(min = 2, max = 100, message = "{jakarta.validation.constraints.Size.message}")
        String name,

        @Size(max = 500, message = "{jakarta.validation.constraints.Size.message}")
        String description,

        @Positive(message = "{jakarta.validation.constraints.Positive.message}")
        BigDecimal price,

        @NotBlank(message = "{jakarta.validation.constraints.NotBlank.message}")
        String category,

        @Positive(message = "{jakarta.validation.constraints.Positive.message}")
        int quantity
) {}
