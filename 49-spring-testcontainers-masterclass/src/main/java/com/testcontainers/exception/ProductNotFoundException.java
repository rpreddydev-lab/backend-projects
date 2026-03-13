package com.testcontainers.exception;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long id) {
        super("Product not found with id: " + id);
    }

    public ProductNotFoundException(String name) {
        super("Product not found with name: " + name);
    }
}
