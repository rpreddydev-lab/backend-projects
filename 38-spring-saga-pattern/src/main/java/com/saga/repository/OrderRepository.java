package com.saga.repository;

import com.saga.model.Order;
import com.saga.model.SagaState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, String> {
    Optional<Order> findByCorrelationId(String correlationId);
    List<Order> findBySagaState(SagaState sagaState);
}
