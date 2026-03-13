package com.cleanarch.application;

import com.cleanarch.domain.Product;
import com.cleanarch.domain.ProductRepository;

/**
 * Use case: create a new product.
 *
 * <p>The application layer orchestrates domain objects and ports.
 * It contains the business workflow but not the business rules (those live in Product).</p>
 */
public class CreateProductUseCase {

    private final ProductRepository productRepository;

    public CreateProductUseCase(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public record Command(String name, java.math.BigDecimal price, String category) {}

    public Product execute(Command command) {
        if (productRepository.existsByName(command.name())) {
            throw new DuplicateProductNameException(command.name());
        }
        Product product = new Product(command.name(), command.price(), command.category());
        return productRepository.save(product);
    }
}
