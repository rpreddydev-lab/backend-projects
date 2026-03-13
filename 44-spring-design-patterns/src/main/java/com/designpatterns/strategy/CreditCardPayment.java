package com.designpatterns.strategy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component @Slf4j
public class CreditCardPayment implements PaymentStrategy {
    @Override public String getName() { return "CREDIT_CARD"; }
    @Override public boolean supports(String paymentType) { return "CREDIT_CARD".equalsIgnoreCase(paymentType); }
    @Override
    public String process(BigDecimal amount, String currency) {
        log.info("Processing CREDIT_CARD payment of {} {}", amount, currency);
        return "CREDIT_CARD payment of %s %s authorized with txn-id CC-%d".formatted(amount, currency, System.nanoTime() % 100000);
    }
}
