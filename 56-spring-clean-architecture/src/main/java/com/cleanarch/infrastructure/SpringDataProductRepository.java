package com.cleanarch.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataProductRepository extends JpaRepository<ProductJpaEntity, Long> {
    boolean existsByName(String name);
}
