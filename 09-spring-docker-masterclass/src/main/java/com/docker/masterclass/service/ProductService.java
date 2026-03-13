package com.docker.masterclass.service;

import com.docker.masterclass.dto.ProductDto;
import com.docker.masterclass.exception.ProductNotFoundException;
import com.docker.masterclass.model.Product;
import com.docker.masterclass.repository.ProductRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * ProductService demonstrates Redis cache integration.
 *
 * <p>Docker concept: The 'products' and 'product' caches live in the Redis container
 * defined in docker-compose.yml. Spring Boot connects via the service name "redis"
 * (Docker DNS resolution) configured in application-docker.properties.
 *
 * <p>Cache annotations:
 * <ul>
 *   <li>{@code @Cacheable}   – read from cache, skip DB on hit</li>
 *   <li>{@code @CachePut}    – always update DB and refresh cache entry</li>
 *   <li>{@code @CacheEvict}  – remove stale entries after write/delete</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private final ProductRepository productRepository;
    private final Counter productCreatedCounter;
    private final Counter productDeletedCounter;
    private final Timer productFetchTimer;

    public ProductService(ProductRepository productRepository,
                          Counter productCreatedCounter,
                          Counter productDeletedCounter,
                          Timer productFetchTimer) {
        this.productRepository = productRepository;
        this.productCreatedCounter = productCreatedCounter;
        this.productDeletedCounter = productDeletedCounter;
        this.productFetchTimer = productFetchTimer;
    }

    // ------------------------------------------------------------------ //
    //  CREATE
    // ------------------------------------------------------------------ //

    @Transactional
    @CacheEvict(cacheNames = "products", allEntries = true)
    public ProductDto.Response create(ProductDto.Request request) {
        log.info("Creating product: {}", request.getName());
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .stock(request.getStock() != null ? request.getStock() : 0)
                .build();
        ProductDto.Response response = toResponse(productRepository.save(product));
        productCreatedCounter.increment();  // ← Prometheus counter
        return response;
    }

    // ------------------------------------------------------------------ //
    //  READ
    // ------------------------------------------------------------------ //

    @Cacheable(cacheNames = "product", key = "#id")
    public ProductDto.Response getById(Long id) {
        log.info("Fetching product {} (cache miss → DB query)", id);
        return productRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Cacheable(cacheNames = "products")
    public List<ProductDto.Response> getAll() {
        log.info("Fetching all active products (cache miss \u2192 DB query)");
        return productFetchTimer.record(() ->
                productRepository.findByActiveTrue()
                        .stream().map(this::toResponse).toList()
        );
    }

    public List<ProductDto.Response> search(String keyword) {
        return productRepository.searchByKeyword(keyword)
                .stream().map(this::toResponse).toList();
    }

    public List<ProductDto.Response> findByPriceRange(BigDecimal min, BigDecimal max) {
        return productRepository.findByPriceRange(min, max)
                .stream().map(this::toResponse).toList();
    }

    // ------------------------------------------------------------------ //
    //  UPDATE
    // ------------------------------------------------------------------ //

    @Transactional
    @Caching(
        put  = @CachePut(cacheNames = "product", key = "#id"),
        evict = @CacheEvict(cacheNames = "products", allEntries = true)
    )
    public ProductDto.Response update(Long id, ProductDto.Request request) {
        log.info("Updating product {}", id);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        if (request.getStock() != null) {
            product.setStock(request.getStock());
        }
        return toResponse(productRepository.save(product));
    }

    // ------------------------------------------------------------------ //
    //  DELETE
    // ------------------------------------------------------------------ //

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "product",  key = "#id"),
        @CacheEvict(cacheNames = "products", allEntries = true)
    })
    public void delete(Long id) {
        log.info("Deleting product {}", id);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        product.setActive(false);
        productRepository.save(product); // soft delete
        productDeletedCounter.increment();  // ← Prometheus counter
    }

    // ------------------------------------------------------------------ //
    //  MAPPER
    // ------------------------------------------------------------------ //

    private ProductDto.Response toResponse(Product p) {
        return ProductDto.Response.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .price(p.getPrice())
                .stock(p.getStock())
                .active(p.getActive())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}
