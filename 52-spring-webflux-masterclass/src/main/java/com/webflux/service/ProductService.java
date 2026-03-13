package com.webflux.service;

import com.webflux.domain.Product;
import com.webflux.domain.ProductRepository;
import com.webflux.dto.ProductRequest;
import com.webflux.dto.ProductResponse;
import com.webflux.exception.ProductNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reactive product service demonstrating key WebFlux concepts:
 * <ul>
 *   <li>{@link Mono} — 0..1 async value</li>
 *   <li>{@link Flux} — 0..N async stream</li>
 *   <li>{@code switchIfEmpty} — handle empty reactive streams</li>
 *   <li>{@code map/flatMap} — transform reactive types</li>
 *   <li>{@code doOnNext/doOnError} — side effects (logging)</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;

    public Flux<ProductResponse> findAll() {
        log.debug("Fetching all products reactively");
        return productRepository.findAll()
                .doOnNext(p -> log.debug("Found product: {}", p.getName()))
                .map(this::toResponse);
    }

    public Mono<ProductResponse> findById(Long id) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException(id)))
                .map(this::toResponse);
    }

    public Flux<ProductResponse> findByMaxPrice(BigDecimal maxPrice) {
        return productRepository.findByPriceLessThanEqual(maxPrice)
                .map(this::toResponse);
    }

    public Flux<ProductResponse> findInStock() {
        return productRepository.findByStockGreaterThan(0)
                .map(this::toResponse);
    }

    public Mono<ProductResponse> create(ProductRequest request) {
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .stock(request.getStock())
                .createdAt(LocalDateTime.now())
                .build();
        return productRepository.save(product)
                .doOnSuccess(p -> log.info("Created product: {}", p.getId()))
                .map(this::toResponse);
    }

    public Mono<ProductResponse> update(Long id, ProductRequest request) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException(id)))
                .flatMap(existing -> {
                    existing.setName(request.getName());
                    existing.setDescription(request.getDescription());
                    existing.setPrice(request.getPrice());
                    existing.setStock(request.getStock());
                    return productRepository.save(existing);
                })
                .map(this::toResponse);
    }

    public Mono<Void> delete(Long id) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException(id)))
                .flatMap(productRepository::delete);
    }

    private ProductResponse toResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .price(p.getPrice())
                .stock(p.getStock())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
