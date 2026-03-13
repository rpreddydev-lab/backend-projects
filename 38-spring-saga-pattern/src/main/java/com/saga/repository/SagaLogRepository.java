package com.saga.repository;

import com.saga.model.SagaLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SagaLogRepository extends JpaRepository<SagaLog, Long> {
    List<SagaLog> findByOrderIdOrderByOccurredAtAsc(String orderId);
    List<SagaLog> findByCorrelationId(String correlationId);
}
