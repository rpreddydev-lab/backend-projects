package com.testcontainers.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByName(String name);

    boolean existsByName(String name);

    List<Product> findByPriceLessThanEqual(BigDecimal maxPrice);

    List<Product> findByStockGreaterThan(int minStock);

    @Query("SELECT p FROM Product p WHERE p.stock = 0")
    List<Product> findOutOfStock();
}
