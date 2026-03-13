package com.testing.repository;

import com.testing.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByName(String name);
    List<Product> findByPriceLessThanEqual(BigDecimal maxPrice);
    List<Product> findByStockQuantityGreaterThan(int minStock);
    boolean existsByName(String name);
}
