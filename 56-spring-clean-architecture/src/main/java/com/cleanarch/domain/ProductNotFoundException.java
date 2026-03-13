package com.cleanarch.domain;

/**
 * Domain exception — no framework dependency.
 */
public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long id) {
        super("Product not found: " + id);
    }
}
