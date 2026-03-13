package com.paymentgateway.service;

import com.paymentgateway.dto.PaymentRequest;
import com.paymentgateway.dto.PaymentResponse;
import com.paymentgateway.dto.RefundRequest;
import com.paymentgateway.dto.RefundResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Async wrappers around PaymentService and RefundService.
 */
@Service
public class AsyncPaymentService {

    private static final Logger log = LoggerFactory.getLogger(AsyncPaymentService.class);

    private final PaymentService paymentService;
    private final RefundService refundService;

    public AsyncPaymentService(PaymentService paymentService, RefundService refundService) {
        this.paymentService = paymentService;
        this.refundService = refundService;
    }

    @Async("paymentTaskExecutor")
    public CompletableFuture<PaymentResponse> initiatePaymentAsync(PaymentRequest request) {
        log.info("[ASYNC] Initiating payment for order={}", request.orderId());
        try {
            PaymentResponse response = paymentService.initiatePayment(request);
            return CompletableFuture.completedFuture(response);
        } catch (Exception e) {
            log.error("[ASYNC] Payment failed: {}", e.getMessage());
            return CompletableFuture.failedFuture(e);
        }
    }

    @Async("paymentTaskExecutor")
    public CompletableFuture<RefundResponse> refundAsync(RefundRequest request) {
        log.info("[ASYNC] Issuing refund for payment={}", request.paymentId());
        try {
            RefundResponse response = refundService.refund(request);
            return CompletableFuture.completedFuture(response);
        } catch (Exception e) {
            log.error("[ASYNC] Refund failed: {}", e.getMessage());
            return CompletableFuture.failedFuture(e);
        }
    }
}
