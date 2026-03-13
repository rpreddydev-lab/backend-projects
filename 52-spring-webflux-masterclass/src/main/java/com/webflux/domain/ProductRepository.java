package com.webflux.domain;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

public interface ProductRepository extends ReactiveCrudRepository<Product, Long> {
    Mono<Product> findByName(String name);
    Flux<Product> findByPriceLessThanEqual(BigDecimal maxPrice);
    Flux<Product> findByStockGreaterThan(int minStock);
}
