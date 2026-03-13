package com.i18n.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating / updating a user.
 *
 * <p>Validation messages intentionally reference keys from
 * {@code messages*.properties} so that constraint violations are
 * returned in the request's locale.
 */
public record UserDto(

        @NotBlank(message = "{jakarta.validation.constraints.NotBlank.message}")
        @Size(min = 2, max = 50, message = "{jakarta.validation.constraints.Size.message}")
        String firstName,

        @NotBlank(message = "{jakarta.validation.constraints.NotBlank.message}")
        @Size(min = 2, max = 50, message = "{jakarta.validation.constraints.Size.message}")
        String lastName,

        @NotBlank(message = "{jakarta.validation.constraints.NotBlank.message}")
        @Email(message = "{jakarta.validation.constraints.Email.message}")
        String email,

        @Min(value = 1,  message = "{jakarta.validation.constraints.Min.message}")
        @Max(value = 150, message = "{jakarta.validation.constraints.Max.message}")
        int age
) {}
