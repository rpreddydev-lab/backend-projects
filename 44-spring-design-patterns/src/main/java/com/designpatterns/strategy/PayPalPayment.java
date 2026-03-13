package com.designpatterns.strategy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component @Slf4j
public class PayPalPayment implements PaymentStrategy {
    @Override public String getName() { return "PAYPAL"; }
    @Override public boolean supports(String paymentType) { return "PAYPAL".equalsIgnoreCase(paymentType); }
    @Override
    public String process(BigDecimal amount, String currency) {
        log.info("Processing PayPal payment of {} {}", amount, currency);
        return "PAYPAL payment of %s %s completed with txn-id PP-%d".formatted(amount, currency, System.nanoTime() % 100000);
    }
}
