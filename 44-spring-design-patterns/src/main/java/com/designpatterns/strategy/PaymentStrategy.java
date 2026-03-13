package com.designpatterns.strategy;

import java.math.BigDecimal;

/**
 * Strategy pattern — defines the algorithm interface for payment processing.
 */
public interface PaymentStrategy {
    String getName();
    String process(BigDecimal amount, String currency);
    boolean supports(String paymentType);
}
