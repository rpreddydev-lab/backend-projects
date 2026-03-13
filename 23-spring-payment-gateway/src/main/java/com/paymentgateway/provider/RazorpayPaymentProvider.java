package com.paymentgateway.provider;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import jakarta.annotation.PostConstruct;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * Razorpay payment provider.
 * Selected when app.payment.provider=RAZORPAY.
 */
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "RAZORPAY")
public class RazorpayPaymentProvider implements PaymentGatewayProvider {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentProvider.class);

    private final PaymentProperties props;
    private com.razorpay.RazorpayClient razorpayClient;

    public RazorpayPaymentProvider(PaymentProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void init() {
        try {
            razorpayClient = new com.razorpay.RazorpayClient(props.getRazorpayKeyId(), props.getRazorpayKeySecret());
            log.info("Razorpay payment provider initialised");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialise Razorpay client", e);
        }
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        try {
            // Razorpay amounts are in smallest currency unit (paise for INR)
            long amountInSmallestUnit = request.amount()
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInSmallestUnit);
            orderRequest.put("currency", request.currency().toUpperCase());
            orderRequest.put("receipt", request.orderId());
            orderRequest.put("partial_payment", false);

            JSONObject notes = new JSONObject();
            notes.put("customer_email", request.customerEmail());
            if (request.customerName() != null) notes.put("customer_name", request.customerName());
            orderRequest.put("notes", notes);

            com.razorpay.Order order = razorpayClient.orders.create(orderRequest);
            String orderId = order.get("id").toString();

            log.info("Razorpay order created: id={} status={}", orderId, order.get("status"));

            // Razorpay uses a checkout URL; return orderId as providerPaymentId
            return ProviderPaymentResult.pending(orderId, null);

        } catch (Exception e) {
            log.error("Razorpay payment failed: {}", e.getMessage());
            throw new PaymentProviderException("Razorpay payment failed: " + e.getMessage(), e);
        }
    }

    @Override
    public String refund(String providerPaymentId, BigDecimal amount, String currency, String reason) {
        try {
            long amountInSmallestUnit = amount
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

            JSONObject refundRequest = new JSONObject();
            refundRequest.put("amount", amountInSmallestUnit);
            if (reason != null) refundRequest.put("notes", new JSONObject().put("reason", reason));

            com.razorpay.Refund refund = razorpayClient.payments.refund(providerPaymentId, refundRequest);
            String refundId = refund.get("id").toString();
            log.info("Razorpay refund created: refundId={}", refundId);
            return refundId;

        } catch (Exception e) {
            log.error("Razorpay refund failed: {}", e.getMessage());
            throw new PaymentProviderException("Razorpay refund failed: " + e.getMessage(), e);
        }
    }

    @Override
    public ProviderPaymentStatus getPaymentStatus(String providerPaymentId) {
        try {
            com.razorpay.Payment payment = razorpayClient.payments.fetch(providerPaymentId);
            String state = payment.get("status").toString();
            PaymentStatus status = mapRazorpayStatus(state);
            return new ProviderPaymentStatus(providerPaymentId, status, null);
        } catch (Exception e) {
            throw new PaymentProviderException("Failed to retrieve Razorpay payment status", e);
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
            log.warn("Razorpay webhook signature verification failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public PaymentProvider providerName() {
        return PaymentProvider.RAZORPAY;
    }

    @Override
    public boolean isHealthy() {
        try {
            // Fetch payments list with limit 1 as a connectivity check
            razorpayClient.payments.fetchAll(new JSONObject().put("count", 1));
            return true;
        } catch (Exception e) {
            log.warn("Razorpay health check failed: {}", e.getMessage());
            return false;
        }
    }

    private PaymentStatus mapRazorpayStatus(String state) {
        return switch (state != null ? state : "") {
            case "created" -> PaymentStatus.PENDING;
            case "authorized" -> PaymentStatus.AUTHORIZED;
            case "captured" -> PaymentStatus.CAPTURED;
            case "refunded" -> PaymentStatus.REFUNDED;
            case "failed" -> PaymentStatus.FAILED;
            default -> PaymentStatus.PENDING;
        };
    }
}
