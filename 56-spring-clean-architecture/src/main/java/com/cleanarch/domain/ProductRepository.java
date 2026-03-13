package com.cleanarch.domain;

import java.util.List;
import java.util.Optional;

/**
 * Output port — defines how the application layer interacts with persistence.
 *
 * <p>Declared in the domain layer; implemented in the infrastructure layer.
 * This inverts the dependency: infrastructure depends on domain, not vice versa.</p>
 */
public interface ProductRepository {
    Product save(Product product);
    Optional<Product> findById(Long id);
    List<Product> findAll();
    boolean existsByName(String name);
    void deleteById(Long id);
}
