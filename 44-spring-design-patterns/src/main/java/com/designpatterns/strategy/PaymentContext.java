package com.designpatterns.strategy;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Context class for Strategy pattern — delegates payment to appropriate strategy.
 * Spring injects ALL PaymentStrategy beans as a List.
 */
@Service
@RequiredArgsConstructor
public class PaymentContext {

    private final List<PaymentStrategy> strategies;

    public String pay(String paymentType, BigDecimal amount, String currency) {
        return strategies.stream()
                .filter(s -> s.supports(paymentType))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported payment type: " + paymentType))
                .process(amount, currency);
    }

    public List<String> availablePaymentTypes() {
        return strategies.stream().map(PaymentStrategy::getName).toList();
    }
}
