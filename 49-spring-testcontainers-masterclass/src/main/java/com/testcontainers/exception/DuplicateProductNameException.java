package com.testcontainers.exception;

public class DuplicateProductNameException extends RuntimeException {
    public DuplicateProductNameException(String name) {
        super("Product already exists with name: " + name);
    }
}
