package com.testing.dto;

import jakarta.validation.constraints.*;

public record UserRequest(
        @NotBlank @Size(min = 2, max = 50) String name,
        @NotBlank @Email String email
) {}
