package com.batchmaster.processor;

import com.batchmaster.domain.Product;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Enriches Product items after validation:
 * - Upper-cases SKU
 * - Defaults missing currency/status values
 * - Calculates and sets margin percentage (stored in description if blank)
 *
 * Demonstrates: chained processor pattern used in CompositeItemProcessor.
 */
@Component
public class ProductEnrichmentProcessor implements ItemProcessor<Product, Product> {

    @Override
    public Product process(Product product) {
        // Normalize SKU to uppercase
        if (product.getSku() != null) {
            product.setSku(product.getSku().toUpperCase());
        }

        // Default status to ACTIVE if missing
        if (product.getStatus() == null || product.getStatus().isBlank()) {
            product.setStatus("ACTIVE");
        }

        // Ensure stock is non-negative
        if (product.getStockQuantity() == null || product.getStockQuantity() < 0) {
            product.setStockQuantity(0);
        }

        // Append margin note to description
        if (product.getCost() != null && product.getPrice() != null
                && product.getCost().compareTo(BigDecimal.ZERO) > 0
                && product.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal margin = product.getPrice()
                    .subtract(product.getCost())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(product.getPrice(), 2, java.math.RoundingMode.HALF_UP);
            String existingDesc = product.getDescription() != null ? product.getDescription() : "";
            product.setDescription(existingDesc + " [Margin: " + margin + "%]");
        }

        return product;
    }
}
