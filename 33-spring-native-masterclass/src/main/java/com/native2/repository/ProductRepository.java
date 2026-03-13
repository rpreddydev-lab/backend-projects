package com.native2.repository;

import com.native2.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Product}.
 *
 * All query methods are defined as interface-derived queries so that
 * Spring Data can generate proxy implementations — this is compatible
 * with GraalVM AOT processing because no dynamic proxy bytecode is created
 * at image-build time beyond what the AOT compiler already knows about.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategory(String category);

    List<Product> findByActiveTrue();

    List<Product> findByCategoryAndActiveTrue(String category);

    List<Product> findByName(String name);
}
