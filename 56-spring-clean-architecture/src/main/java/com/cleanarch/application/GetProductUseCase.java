package com.cleanarch.application;

import com.cleanarch.domain.Product;
import com.cleanarch.domain.ProductNotFoundException;
import com.cleanarch.domain.ProductRepository;

public class GetProductUseCase {

    private final ProductRepository productRepository;

    public GetProductUseCase(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product execute(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }
}
