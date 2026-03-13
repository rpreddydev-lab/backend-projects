package com.ddd.domain.model;

import java.util.Objects;

/**
 * Value Object: CustomerId — a strongly-typed identifier.
 *
 * <p>Using a typed ID instead of {@code String} everywhere prevents
 * accidentally passing the wrong ID type to a method.</p>
 */
public record CustomerId(String value) {

    public CustomerId {
        Objects.requireNonNull(value, "CustomerId value must not be null");
        if (value.isBlank()) throw new IllegalArgumentException("CustomerId must not be blank");
    }

    public static CustomerId of(String value) {
        return new CustomerId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
