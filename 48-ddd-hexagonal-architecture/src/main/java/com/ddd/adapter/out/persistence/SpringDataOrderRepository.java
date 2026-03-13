package com.ddd.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository — infrastructure detail.
 * Hidden behind the domain port adapter.
 */
interface SpringDataOrderRepository extends JpaRepository<OrderJpaEntity, Long> {
    List<OrderJpaEntity> findByCustomerId(String customerId);
}
