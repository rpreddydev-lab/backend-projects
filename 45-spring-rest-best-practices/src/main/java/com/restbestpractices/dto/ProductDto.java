package com.restbestpractices.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Product request/response DTO")
public class ProductDto {

    @Schema(description = "Product ID", accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 200)
    @Schema(description = "Product name", example = "MacBook Pro 16", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "Category is required")
    @Schema(description = "Product category", example = "Laptops", requiredMode = Schema.RequiredMode.REQUIRED)
    private String category;

    @NotNull(message = "Price is required")
    @DecimalMin("0.01")
    @Schema(description = "Product price", example = "2499.99", requiredMode = Schema.RequiredMode.REQUIRED)
    private BigDecimal price;

    @Min(0)
    @Schema(description = "Stock quantity", example = "50")
    private Integer stock;

    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime updatedAt;
}
