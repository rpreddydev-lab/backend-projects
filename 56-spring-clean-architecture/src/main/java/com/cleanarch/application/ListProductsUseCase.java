package com.cleanarch.application;

import com.cleanarch.domain.Product;
import com.cleanarch.domain.ProductRepository;

import java.util.List;

public class ListProductsUseCase {

    private final ProductRepository productRepository;

    public ListProductsUseCase(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> execute() {
        return productRepository.findAll();
    }
}
