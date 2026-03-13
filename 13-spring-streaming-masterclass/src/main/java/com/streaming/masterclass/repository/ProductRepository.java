package com.streaming.masterclass.repository;

import com.streaming.masterclass.domain.Product;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Reactive R2DBC repository for Product.
 * Demonstrates: ReactiveCrudRepository with custom queries using @Query.
 */
@Repository
public interface ProductRepository extends R2dbcRepository<Product, Long> {

    Flux<Product> findByCategory(String category);

    Flux<Product> findByAvailableTrue();

    Mono<Product> findByName(String name);

    @Query("SELECT * FROM products WHERE price BETWEEN :min AND :max ORDER BY price")
    Flux<Product> findByPriceBetween(double min, double max);

    @Query("SELECT * FROM products WHERE stock_quantity > 0 AND available = true ORDER BY name")
    Flux<Product> findAllInStock();

    @Query("SELECT COUNT(*) FROM products WHERE category = :category")
    Mono<Long> countByCategory(String category);

    @Query("UPDATE products SET available = :available WHERE id = :id")
    Mono<Void> updateAvailability(Long id, boolean available);
}
