package com.resilience.controller;

import com.resilience.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API for Payment + Retry demos.
 *
 * Try:
 *   POST /api/payments/charge   {"orderId":"ORD-001","amount":99.99}
 *
 * Watch logs to see retry attempts with exponential backoff.
 * Every 3rd underlying call fails, so retries kick in automatically.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Demo: @Retry with fallback */
    @PostMapping("/charge")
    public ResponseEntity<Map<String, String>> charge(@RequestBody Map<String, Object> body) {
        String orderId = (String) body.get("orderId");
        double amount = Double.parseDouble(body.get("amount").toString());
        String result = paymentService.charge(orderId, amount);
        return ResponseEntity.ok(Map.of("transactionId", result));
    }

    /** Demo: @Retry without fallback — exception propagates on exhaustion */
    @PostMapping("/charge-strict")
    public ResponseEntity<Map<String, String>> chargeStrict(@RequestBody Map<String, Object> body) {
        String orderId = (String) body.get("orderId");
        double amount = Double.parseDouble(body.get("amount").toString());
        String result = paymentService.chargeWithNoFallback(orderId, amount);
        return ResponseEntity.ok(Map.of("transactionId", result));
    }
}
