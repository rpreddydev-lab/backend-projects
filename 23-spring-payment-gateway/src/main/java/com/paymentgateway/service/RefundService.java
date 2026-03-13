package com.paymentgateway.service;

import com.paymentgateway.domain.*;
import com.paymentgateway.dto.RefundRequest;
import com.paymentgateway.dto.RefundResponse;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.exception.RefundAmountExceededException;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.provider.PaymentProviderException;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.RefundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    private final PaymentGatewayProvider provider;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    public RefundService(PaymentGatewayProvider provider,
                         PaymentRepository paymentRepository,
                         RefundRepository refundRepository) {
        this.provider = provider;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
    }

    /**
     * Issues a (partial or full) refund for a completed payment.
     */
    public RefundResponse refund(RefundRequest request) {
        Payment payment = paymentRepository.findById(request.paymentId())
            .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + request.paymentId()));

        validateRefundEligibility(payment, request.amount());

        // Create refund record
        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(request.amount());
        refund.setCurrency(payment.getCurrency());
        refund.setReason(request.reason());
        refund.setStatus(RefundStatus.PROCESSING);
        refundRepository.save(refund);

        try {
            String providerRefundId = provider.refund(
                payment.getProviderPaymentId(),
                request.amount(),
                payment.getCurrency(),
                request.reason()
            );

            refund.setProviderRefundId(providerRefundId);
            refund.setStatus(RefundStatus.SUCCEEDED);
            refund.setProcessedAt(Instant.now());
            refundRepository.save(refund);

            // Update payment's refunded amount and status
            BigDecimal newRefundedAmount = payment.getRefundedAmount().add(request.amount());
            payment.setRefundedAmount(newRefundedAmount);

            if (newRefundedAmount.compareTo(payment.getAmount()) >= 0) {
                payment.setStatus(PaymentStatus.REFUNDED);
            } else {
                payment.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
            }
            paymentRepository.save(payment);

            log.info("Refund succeeded: refundId={} paymentId={} amount={}", refund.getId(), payment.getId(), request.amount());

        } catch (PaymentProviderException e) {
            log.error("Refund failed: paymentId={} reason={}", payment.getId(), e.getMessage());
            refund.setStatus(RefundStatus.FAILED);
            refund.setFailureReason(e.getMessage());
            refundRepository.save(refund);
            throw e;
        }

        return RefundResponse.from(refund);
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getRefundsForPayment(String paymentId) {
        return refundRepository.findByPaymentId(paymentId)
            .stream().map(RefundResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RefundResponse getRefund(String refundId) {
        return refundRepository.findById(refundId)
            .map(RefundResponse::from)
            .orElseThrow(() -> new PaymentNotFoundException("Refund not found: " + refundId));
    }

    private void validateRefundEligibility(Payment payment, BigDecimal amount) {
        List<PaymentStatus> refundableStatuses = List.of(
            PaymentStatus.COMPLETED, PaymentStatus.CAPTURED,
            PaymentStatus.PARTIALLY_REFUNDED
        );
        if (!refundableStatuses.contains(payment.getStatus())) {
            throw new PaymentStateException(
                "Payment is not eligible for refund. Current status: " + payment.getStatus());
        }

        BigDecimal availableForRefund = payment.getAmount().subtract(payment.getRefundedAmount());
        if (amount.compareTo(availableForRefund) > 0) {
            throw new RefundAmountExceededException(
                "Refund amount " + amount + " exceeds available amount " + availableForRefund);
        }
    }
}
