package com.cleanarch.application;

public class DuplicateProductNameException extends RuntimeException {
    public DuplicateProductNameException(String name) {
        super("Product with name already exists: " + name);
    }
}
