package com.cqrs.domain.repository;

import com.cqrs.domain.model.Order;
import com.cqrs.domain.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * OrderRepository — write-side persistence for the Order aggregate.
 *
 * Only the command side uses this repository.
 * The query side reads from OrderView (denormalized projection).
 */
public interface OrderRepository extends JpaRepository<Order, String> {

    List<Order> findByCustomerId(String customerId);

    List<Order> findByStatus(OrderStatus status);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.customerId = :customerId AND o.status = 'PENDING'")
    long countPendingByCustomer(String customerId);
}
