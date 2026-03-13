package com.cleanarch.infrastructure;

import com.cleanarch.domain.Product;
import com.cleanarch.domain.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Adapter: implements the domain port {@link ProductRepository} using Spring Data JPA.
 *
 * <p>This class is the only place that knows about JPA. The domain and application layers
 * are completely unaware of Spring Data or Hibernate.</p>
 */
@Repository
@RequiredArgsConstructor
public class ProductRepositoryAdapter implements ProductRepository {

    private final SpringDataProductRepository jpa;

    @Override
    public Product save(Product product) {
        ProductJpaEntity entity = toEntity(product);
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Product> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<Product> findAll() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByName(String name) {
        return jpa.existsByName(name);
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }

    // ── Mapping ────────────────────────────────────────────────────

    private ProductJpaEntity toEntity(Product p) {
        return ProductJpaEntity.builder()
                .id(p.getId())
                .name(p.getName())
                .price(p.getPrice())
                .category(p.getCategory())
                .build();
    }

    private Product toDomain(ProductJpaEntity e) {
        return new Product(e.getId(), e.getName(), e.getPrice(), e.getCategory());
    }
}
