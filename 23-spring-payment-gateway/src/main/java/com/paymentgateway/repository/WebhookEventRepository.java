package com.paymentgateway.repository;

import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.WebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WebhookEventRepository extends JpaRepository<WebhookEvent, String> {

    Optional<WebhookEvent> findByProviderEventId(String providerEventId);

    boolean existsByProviderEventId(String providerEventId);

    @Query("""
        SELECT w FROM WebhookEvent w
        WHERE w.processed = false
          AND w.processingAttempts < :maxAttempts
        ORDER BY w.createdAt ASC
        """)
    List<WebhookEvent> findUnprocessed(@Param("maxAttempts") int maxAttempts);

    List<WebhookEvent> findByPaymentId(String paymentId);

    long countByProvider(PaymentProvider provider);

    long countByProcessed(boolean processed);
}
