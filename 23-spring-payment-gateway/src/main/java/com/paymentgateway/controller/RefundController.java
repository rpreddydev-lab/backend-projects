package com.paymentgateway.controller;

import com.paymentgateway.dto.RefundRequest;
import com.paymentgateway.dto.RefundResponse;
import com.paymentgateway.service.RefundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/refunds")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    /** Issue a refund (partial or full) */
    @PostMapping
    public ResponseEntity<RefundResponse> refund(@Valid @RequestBody RefundRequest request) {
        RefundResponse response = refundService.refund(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Get a specific refund by ID */
    @GetMapping("/{refundId}")
    public ResponseEntity<RefundResponse> getRefund(@PathVariable String refundId) {
        return ResponseEntity.ok(refundService.getRefund(refundId));
    }

    /** Get all refunds for a payment */
    @GetMapping("/by-payment/{paymentId}")
    public ResponseEntity<List<RefundResponse>> getRefundsForPayment(@PathVariable String paymentId) {
        return ResponseEntity.ok(refundService.getRefundsForPayment(paymentId));
    }
}
