package com.idempotency.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.idempotency.domain.*;
import com.idempotency.dto.PaymentRequest;
import com.idempotency.dto.PaymentResponse;
import com.idempotency.exception.PaymentNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Payment service demonstrating idempotency using a database-backed idempotency key store.
 *
 * <p>Idempotency key lifecycle:</p>
 * <pre>
 *   Client → POST /api/payments [Idempotency-Key: uuid-1234]
 *        ↓
 *   Check DB for uuid-1234
 *        ↓                       ↓
 *   NOT found                 FOUND (duplicate)
 *        ↓                       ↓
 *   Process payment          Return cached response
 *   Store result             (same 201 + body)
 *   Return 201 Created
 * </pre>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final IdempotencyRecordRepository idempotencyRepo;
    private final ObjectMapper objectMapper;

    public List<PaymentResponse> findAll() {
        return paymentRepository.findAll().stream().map(this::toResponse).toList();
    }

    public PaymentResponse findById(Long id) {
        return paymentRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new PaymentNotFoundException(id));
    }

    /**
     * Processes a payment with idempotency guarantee.
     *
     * @param idempotencyKey client-provided idempotency key (UUID)
     * @param request        payment details
     * @return the payment response (may be from cache on duplicate)
     */
    @Transactional
    public IdempotencyResult processPayment(String idempotencyKey, PaymentRequest request) {
        // Check for existing idempotency record
        Optional<IdempotencyRecord> existing = idempotencyRepo.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            log.info("Duplicate request detected for idempotency-key={}, returning cached response",
                    idempotencyKey);
            IdempotencyRecord record = existing.get();
            return new IdempotencyResult(true, record.getHttpStatus(), record.getResponseBody());
        }

        // Process the payment
        Payment payment = Payment.builder()
                .customerId(request.getCustomerId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .status(PaymentStatus.COMPLETED)
                .build();
        payment = paymentRepository.save(payment);
        log.info("Payment {} processed for customer={}", payment.getId(), request.getCustomerId());

        // Store idempotency record.
        // Catches DataIntegrityViolationException to handle the TOCTOU race:
        // two concurrent requests may both pass the findBy check and race to save.
        // The loser re-fetches and returns the winner's cached response.
        PaymentResponse response = toResponse(payment);
        String responseJson = toJson(response);
        IdempotencyRecord record = IdempotencyRecord.builder()
                .idempotencyKey(idempotencyKey)
                .httpStatus(201)
                .responseBody(responseJson)
                .resourceId(payment.getId())
                .build();
        try {
            idempotencyRepo.save(record);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Race condition detected for idempotency-key={}, returning winner's cached response",
                    idempotencyKey);
            IdempotencyRecord winner = idempotencyRepo.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException(
                            "Idempotency record missing after constraint violation"));
            return new IdempotencyResult(true, winner.getHttpStatus(), winner.getResponseBody());
        }

        return new IdempotencyResult(false, 201, responseJson);
    }

    /**
     * TTL cleanup: removes expired idempotency records to prevent unbounded table growth.
     * Runs daily at 02:00 UTC.
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void cleanupExpiredRecords() {
        int deleted = idempotencyRepo.deleteAllByExpiresAtBefore(LocalDateTime.now());
        log.info("Idempotency cleanup: deleted {} expired records", deleted);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize payment response", e);
            throw new IllegalStateException("Failed to serialize payment response", e);
        }
    }

    private PaymentResponse toResponse(Payment p) {
        return PaymentResponse.builder()
                .id(p.getId())
                .customerId(p.getCustomerId())
                .amount(p.getAmount())
                .currency(p.getCurrency())
                .status(p.getStatus())
                .createdAt(p.getCreatedAt())
                .build();
    }

    /**
     * Result of idempotent payment processing.
     */
    public record IdempotencyResult(boolean duplicate, int httpStatus, String responseBody) {}
}
