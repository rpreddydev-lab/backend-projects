package com.testing.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record OrderRequest(
        @NotNull Long userId,
        @NotEmpty List<@NotNull OrderItemRequest> items
) {}
