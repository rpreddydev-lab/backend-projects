package com.testing.dto;

import com.testing.entity.Product;
import java.math.BigDecimal;

public record ProductResponse(Long id, String name, BigDecimal price, int stockQuantity) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getPrice(), p.getStockQuantity());
    }
}
