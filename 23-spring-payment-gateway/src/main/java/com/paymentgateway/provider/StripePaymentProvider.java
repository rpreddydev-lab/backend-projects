package com.paymentgateway.provider;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.Webhook;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Stripe payment provider.
 * Selected when app.payment.provider=STRIPE.
 */
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "STRIPE")
public class StripePaymentProvider implements PaymentGatewayProvider {

    private static final Logger log = LoggerFactory.getLogger(StripePaymentProvider.class);

    private final PaymentProperties props;

    public StripePaymentProvider(PaymentProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        Stripe.apiKey = props.getStripeSecretKey();
        log.info("Stripe payment provider initialised");
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        try {
            // Stripe amounts are in smallest currency unit (cents for USD)
            long amountInCents = request.amount()
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

            PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount(amountInCents)
                .setCurrency(request.currency().toLowerCase())
                .setDescription(request.description())
                .setReceiptEmail(request.customerEmail());

            if (request.paymentMethod() != null) {
                builder.addPaymentMethodType("card");
            } else {
                builder.addPaymentMethodType("card");
            }

            if (request.returnUrl() != null) {
                builder.setConfirmationMethod(PaymentIntentCreateParams.ConfirmationMethod.AUTOMATIC);
            }

            PaymentIntent intent = PaymentIntent.create(builder.build());

            log.info("Stripe PaymentIntent created: id={} status={}", intent.getId(), intent.getStatus());

            return ProviderPaymentResult.success(intent.getId(), intent.getClientSecret(), null);

        } catch (StripeException e) {
            log.error("Stripe payment failed: code={} message={}", e.getCode(), e.getMessage());
            throw new PaymentProviderException("Stripe payment failed: " + e.getMessage(), e.getCode(), e);
        }
    }

    @Override
    public String refund(String providerPaymentId, BigDecimal amount, String currency, String reason) {
        try {
            long amountInCents = amount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

            RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(providerPaymentId)
                .setAmount(amountInCents)
                .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                .build();

            Refund refund = Refund.create(params);
            log.info("Stripe refund created: refundId={} paymentId={}", refund.getId(), providerPaymentId);
            return refund.getId();

        } catch (StripeException e) {
            log.error("Stripe refund failed: {}", e.getMessage());
            throw new PaymentProviderException("Stripe refund failed: " + e.getMessage(), e.getCode(), e);
        }
    }

    @Override
    public ProviderPaymentStatus getPaymentStatus(String providerPaymentId) {
        try {
            PaymentIntent intent = PaymentIntent.retrieve(providerPaymentId);
            PaymentStatus status = mapStripeStatus(intent.getStatus());
            return new ProviderPaymentStatus(providerPaymentId, status, null);
        } catch (StripeException e) {
            throw new PaymentProviderException("Failed to retrieve Stripe payment status", e.getCode(), e);
        }
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
        try {
            Webhook.constructEvent(rawPayload, signature, secret);
            return true;
        } catch (SignatureVerificationException e) {
            log.warn("Stripe webhook signature verification failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public PaymentProvider providerName() {
        return PaymentProvider.STRIPE;
    }

    @Override
    public boolean isHealthy() {
        try {
            // Lightweight API call to verify connectivity
            com.stripe.model.Balance.retrieve();
            return true;
        } catch (StripeException e) {
            log.warn("Stripe health check failed: {}", e.getMessage());
            return false;
        }
    }

    private PaymentStatus mapStripeStatus(String stripeStatus) {
        return switch (stripeStatus) {
            case "requires_payment_method", "requires_confirmation", "requires_action" -> PaymentStatus.PENDING;
            case "processing" -> PaymentStatus.PROCESSING;
            case "requires_capture" -> PaymentStatus.AUTHORIZED;
            case "succeeded" -> PaymentStatus.COMPLETED;
            case "canceled" -> PaymentStatus.CANCELLED;
            default -> PaymentStatus.PENDING;
        };
    }
}
