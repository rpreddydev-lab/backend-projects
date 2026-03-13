package com.paymentgateway.controller;

import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.*;
import com.paymentgateway.service.AsyncPaymentService;
import com.paymentgateway.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final AsyncPaymentService asyncPaymentService;

    public PaymentController(PaymentService paymentService, AsyncPaymentService asyncPaymentService) {
        this.paymentService = paymentService;
        this.asyncPaymentService = asyncPaymentService;
    }

    /** Initiate a synchronous payment */
    @PostMapping
    public ResponseEntity<PaymentResponse> initiatePayment(@Valid @RequestBody PaymentRequest request) {
        PaymentResponse response = paymentService.initiatePayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Initiate a payment asynchronously — returns 202 Accepted immediately */
    @PostMapping("/async")
    public ResponseEntity<Void> initiatePaymentAsync(@Valid @RequestBody PaymentRequest request) {
        asyncPaymentService.initiatePaymentAsync(request);
        return ResponseEntity.accepted().build();
    }

    /** Get full payment details including refunds */
    @GetMapping("/{id}")
    public ResponseEntity<PaymentDetailResponse> getPayment(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.getPaymentDetail(id));
    }

    /** List all payments (paginated) */
    @GetMapping
    public ResponseEntity<Page<PaymentResponse>> listPayments(
            @RequestParam(required = false) PaymentStatus status,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        if (status != null) {
            return ResponseEntity.ok(paymentService.listByStatus(status, pageable));
        }
        return ResponseEntity.ok(paymentService.listPayments(pageable));
    }

    /** List payments by customer email */
    @GetMapping("/by-customer")
    public ResponseEntity<Page<PaymentResponse>> listByCustomer(
            @RequestParam String email,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(paymentService.listByCustomer(email, pageable));
    }

    /** List payments by order ID */
    @GetMapping("/by-order/{orderId}")
    public ResponseEntity<Page<PaymentResponse>> listByOrder(
            @PathVariable String orderId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(paymentService.listByOrder(orderId, pageable));
    }

    /** Capture an authorized payment */
    @PostMapping("/{id}/capture")
    public ResponseEntity<PaymentResponse> capturePayment(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.capturePayment(id));
    }

    /** Cancel a payment */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<PaymentResponse> cancelPayment(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.cancelPayment(id));
    }

    /** Retry a failed payment */
    @PostMapping("/{id}/retry")
    public ResponseEntity<PaymentResponse> retryPayment(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.retryPayment(id));
    }

    /** Get aggregate payment statistics */
    @GetMapping("/stats")
    public ResponseEntity<PaymentStatsDto> getStats() {
        return ResponseEntity.ok(paymentService.getStats());
    }
}
