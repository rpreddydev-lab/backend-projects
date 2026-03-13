package com.paymentgateway.provider;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import com.paypal.api.payments.*;
import com.paypal.base.rest.APIContext;
import com.paypal.base.rest.PayPalRESTException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * PayPal payment provider.
 * Selected when app.payment.provider=PAYPAL.
 */
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "PAYPAL")
public class PayPalPaymentProvider implements PaymentGatewayProvider {

    private static final Logger log = LoggerFactory.getLogger(PayPalPaymentProvider.class);

    private final PaymentProperties props;
    private APIContext apiContext;

    public PayPalPaymentProvider(PaymentProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        apiContext = new APIContext(props.getPaypalClientId(), props.getPaypalClientSecret(), props.getPaypalMode());
        log.info("PayPal payment provider initialised (mode={})", props.getPaypalMode());
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        try {
            Amount amount = new Amount();
            amount.setCurrency(request.currency().toUpperCase());
            amount.setTotal(request.amount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());

            Transaction transaction = new Transaction();
            transaction.setDescription(request.description() != null ? request.description() : "Payment");
            transaction.setAmount(amount);

            List<Transaction> transactions = List.of(transaction);

            Payer payer = new Payer();
            payer.setPaymentMethod("paypal");

            com.paypal.api.payments.Payment payment = new com.paypal.api.payments.Payment();
            payment.setIntent("sale");
            payment.setPayer(payer);
            payment.setTransactions(transactions);

            RedirectUrls redirectUrls = new RedirectUrls();
            redirectUrls.setReturnUrl(request.returnUrl() != null ? request.returnUrl() : "https://example.com/return");
            redirectUrls.setCancelUrl(request.cancelUrl() != null ? request.cancelUrl() : "https://example.com/cancel");
            payment.setRedirectUrls(redirectUrls);

            com.paypal.api.payments.Payment createdPayment = payment.create(apiContext);

            String approvalUrl = createdPayment.getLinks().stream()
                .filter(link -> "approval_url".equals(link.getRel()))
                .findFirst()
                .map(Links::getHref)
                .orElse(null);

            log.info("PayPal payment created: id={} state={}", createdPayment.getId(), createdPayment.getState());
            return ProviderPaymentResult.pending(createdPayment.getId(), approvalUrl);

        } catch (PayPalRESTException e) {
            log.error("PayPal payment failed: {}", e.getMessage());
            throw new PaymentProviderException("PayPal payment failed: " + e.getMessage(), e);
        }
    }

    @Override
    public String refund(String providerPaymentId, BigDecimal amount, String currency, String reason) {
        try {
            // In PayPal, we need a sale ID to refund. Using payment ID as approximation.
            Sale sale = Sale.get(apiContext, providerPaymentId);

            RefundRequest refundRequest = new RefundRequest();
            Amount refundAmount = new Amount();
            refundAmount.setCurrency(currency.toUpperCase());
            refundAmount.setTotal(amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
            refundRequest.setAmount(refundAmount);
            if (reason != null) refundRequest.setDescription(reason);

            DetailedRefund refund = sale.refund(apiContext, refundRequest);
            log.info("PayPal refund created: refundId={}", refund.getId());
            return refund.getId();

        } catch (PayPalRESTException e) {
            log.error("PayPal refund failed: {}", e.getMessage());
            throw new PaymentProviderException("PayPal refund failed: " + e.getMessage(), e);
        }
    }

    @Override
    public ProviderPaymentStatus getPaymentStatus(String providerPaymentId) {
        try {
            com.paypal.api.payments.Payment payment =
                com.paypal.api.payments.Payment.get(apiContext, providerPaymentId);
            PaymentStatus status = mapPayPalState(payment.getState());
            return new ProviderPaymentStatus(providerPaymentId, status, null);
        } catch (PayPalRESTException e) {
            throw new PaymentProviderException("Failed to retrieve PayPal payment status", e);
        }
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] computed = mac.doFinal(rawPayload.getBytes(StandardCharsets.UTF_8));
            String computedHex = HexFormat.of().formatHex(computed);
            return computedHex.equalsIgnoreCase(signature);
        } catch (Exception e) {
            log.warn("PayPal webhook signature verification failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public PaymentProvider providerName() {
        return PaymentProvider.PAYPAL;
    }

    @Override
    public boolean isHealthy() {
        try {
            // Attempt a trivial API call
            apiContext.getAccessToken();
            return true;
        } catch (Exception e) {
            log.warn("PayPal health check failed: {}", e.getMessage());
            return false;
        }
    }

    private PaymentStatus mapPayPalState(String state) {
        return switch (state != null ? state : "") {
            case "created" -> PaymentStatus.PENDING;
            case "approved" -> PaymentStatus.AUTHORIZED;
            case "completed", "sale.completed" -> PaymentStatus.COMPLETED;
            case "failed" -> PaymentStatus.FAILED;
            case "cancelled" -> PaymentStatus.CANCELLED;
            default -> PaymentStatus.PENDING;
        };
    }
}
