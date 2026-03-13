package com.saga.service;

import com.saga.event.OrderCreatedEvent;
import com.saga.event.PaymentResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Simulates payment processing.
 * Business rule: orders over 10 000 are declined.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final BigDecimal MAX_ALLOWED = new BigDecimal("10000");

    public PaymentResultEvent processPayment(OrderCreatedEvent event) {
        log.info("Processing payment for order {} (amount={})", event.getOrderId(), event.getAmount());
        boolean success = event.getAmount() == null || event.getAmount().compareTo(MAX_ALLOWED) <= 0;
        String failureReason = success ? null : "Payment declined: amount exceeds limit";
        String transactionId = success ? "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() : null;
        log.info("Payment result for order {}: success={}", event.getOrderId(), success);
        return new PaymentResultEvent(
                UUID.randomUUID().toString(),
                event.getOrderId(),
                event.getCorrelationId(),
                success,
                transactionId,
                failureReason
        );
    }
}
