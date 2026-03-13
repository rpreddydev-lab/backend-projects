package com.cqrs.readmodel;

import com.cqrs.domain.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * OrderViewRepository — read-only repository for the OrderView projection.
 * Only the query side uses this.
 */
public interface OrderViewRepository extends JpaRepository<OrderView, String> {

    List<OrderView> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    List<OrderView> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    long countByCustomerId(String customerId);

    long countByStatus(OrderStatus status);

    @Query("SELECT o FROM OrderView o WHERE o.customerId = :customerId AND o.status = :status")
    List<OrderView> findByCustomerAndStatus(String customerId, OrderStatus status);
}
