package com.streaming.masterclass.service;

import com.streaming.masterclass.domain.Product;
import com.streaming.masterclass.repository.ProductRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Reactive product service — demonstrates Flux/Mono operators, error handling,
 * backpressure, and R2DBC reactive data access.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Returns all products as a cold Flux (lazy — executes on subscription). */
    public Flux<Product> getAllProducts() {
        return productRepository.findAll()
                .onErrorResume(e -> Flux.error(new RuntimeException("Failed to fetch products", e)));
    }

    /** Returns a single product by ID — Mono (0 or 1 item). */
    public Mono<Product> getProductById(Long id) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException("Product not found: " + id)));
    }

    /** Returns all available in-stock products. */
    public Flux<Product> getAvailableProducts() {
        return productRepository.findAllInStock();
    }

    /** Returns products by category. */
    public Flux<Product> getProductsByCategory(String category) {
        return productRepository.findByCategory(category);
    }

    /** Returns products in a price range. */
    public Flux<Product> getProductsByPriceRange(double min, double max) {
        return productRepository.findByPriceBetween(min, max);
    }

    /** Creates a product reactively. */
    public Mono<Product> createProduct(Product product) {
        return productRepository.save(product);
    }

    /** Updates a product reactively. */
    public Mono<Product> updateProduct(Long id, Product updated) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException("Product not found: " + id)))
                .flatMap(existing -> {
                    existing.setName(updated.getName());
                    existing.setCategory(updated.getCategory());
                    existing.setPrice(updated.getPrice());
                    existing.setStockQuantity(updated.getStockQuantity());
                    existing.setDescription(updated.getDescription());
                    existing.setAvailable(updated.isAvailable());
                    return productRepository.save(existing);
                });
    }

    /** Deletes a product by ID reactively. */
    public Mono<Void> deleteProduct(Long id) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException("Product not found: " + id)))
                .flatMap(productRepository::delete);
    }

    /** Counts products in a category. */
    public Mono<Long> countByCategory(String category) {
        return productRepository.countByCategory(category);
    }

    /**
     * Returns a live stream of products — simulates continuous reads.
     * Demonstrates: Flux + delayElements for paced streaming.
     */
    public Flux<Product> streamAllProducts(Duration delay) {
        return productRepository.findAll()
                .delayElements(delay);
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(String msg) { super(msg); }
    }
}
