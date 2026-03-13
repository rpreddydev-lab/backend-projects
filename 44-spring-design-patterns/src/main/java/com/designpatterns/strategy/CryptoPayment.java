package com.designpatterns.strategy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component @Slf4j
public class CryptoPayment implements PaymentStrategy {
    @Override public String getName() { return "CRYPTO"; }
    @Override public boolean supports(String paymentType) { return "CRYPTO".equalsIgnoreCase(paymentType); }
    @Override
    public String process(BigDecimal amount, String currency) {
        log.info("Processing CRYPTO payment of {} {}", amount, currency);
        return "CRYPTO payment of %s %s broadcast with hash CRYPTO-%d".formatted(amount, currency, System.nanoTime() % 100000);
    }
}
