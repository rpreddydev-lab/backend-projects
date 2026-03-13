package com.cleanarch.application;

import com.cleanarch.domain.Product;
import com.cleanarch.domain.ProductNotFoundException;
import com.cleanarch.domain.ProductRepository;

import java.math.BigDecimal;

public class UpdateProductUseCase {

    private final ProductRepository productRepository;

    public UpdateProductUseCase(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public record Command(Long id, String name, BigDecimal price, String category) {}

    public Product execute(Command command) {
        Product product = productRepository.findById(command.id())
                .orElseThrow(() -> new ProductNotFoundException(command.id()));
        // Apply domain mutations (validators run inside rename/updatePrice)
        product.rename(command.name());
        product.updatePrice(command.price());
        product.updateCategory(command.category());
        return productRepository.save(product);
    }
}
