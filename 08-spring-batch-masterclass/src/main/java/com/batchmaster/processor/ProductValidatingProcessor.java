package com.batchmaster.processor;

import com.batchmaster.domain.Product;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Validates Product items using Bean Validation (JSR-303).
 * Demonstrates: ValidatingItemProcessor pattern with manual validator call.
 * Invalid items throw an exception, triggering the job's skip policy.
 */
@Component
public class ProductValidatingProcessor implements ItemProcessor<Product, Product> {

    @Autowired
    private Validator validator;

    @Override
    public Product process(Product product) throws Exception {
        // Filter DISCONTINUED products (returns null = filtered, not skipped)
        if ("DISCONTINUED".equalsIgnoreCase(product.getStatus())) {
            return null;
        }

        Set<ConstraintViolation<Product>> violations = validator.validate(product);
        if (!violations.isEmpty()) {
            String messages = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining(", "));
            throw new IllegalArgumentException("Product validation failed [" + product.getSku() + "]: " + messages);
        }
        return product;
    }
}
