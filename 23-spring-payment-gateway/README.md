# 23 — Spring Payment Gateway

## What Is This Project?

A **comprehensive Spring Boot payment gateway reference** covering payment processing
via Stripe, PayPal, Razorpay, and a Mock provider, using the **Strategy pattern** to
swap providers with a config change. Covers idempotency keys, webhook signature
verification, refunds, async processing, and full payment audit records.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "How do I integrate Stripe without coupling my service to the Stripe SDK?" | `PaymentGatewayProvider` interface + `@ConditionalOnProperty` — `PaymentService` depends only on the interface |
| "What if the payment API call is made twice by a retry?" | `idempotencyKey` — check `paymentRepository.findByIdempotencyKey()` first; return existing record instead of charging twice |
| "How do I verify that a webhook is really from Stripe?" | `Webhook.constructEvent(rawBody, signatureHeader, webhookSecret)` — HMAC-SHA256 signature check |
| "Stripe payments are slow — I don't want to block the HTTP thread" | `AsyncPaymentService.initiatePaymentAsync()` — `@Async("paymentExecutor")` thread pool |
| "The payment API is flaky" | `@Retryable(retryFor = PaymentProviderException.class, maxAttempts = 3, backoff = @Backoff(delay=1000, multiplier=2))` |
| "I need to track full payment history — attempts, failure reasons, provider IDs" | `Payment` JPA entity: `PENDING → PROCESSING → SUCCEEDED / FAILED`, `providerPaymentId`, `failureCode`, `failureReason` |

---

## How Is It Implemented?

```
POST /api/payments
│
▼
┌──────────────────────────────────────────────────┐
│  PaymentController                               │
└──────────────────────┬───────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────┐
│  PaymentService                                  │
│  1. Idempotency check                            │
│  2. Create Payment (PENDING)                     │
│  3. @Retryable → provider.createPayment()        │
│  4. Update to SUCCEEDED / FAILED                 │
│  5. Micrometer: payment.success.total            │
└──────────────────────┬───────────────────────────┘
                       │
          ┌────────────┼────────────┐
          ▼            ▼            ▼
┌──────────────┐ ┌──────────┐ ┌──────────────┐
│ Stripe       │ │ PayPal   │ │ Razorpay     │
│ PaymentIntent│ │ OrdersAPI│ │ RazorpayClient│
│ @Conditional │ │ @Cond.   │ │ @Conditional  │
└──────────────┘ └──────────┘ └──────────────┘

POST /api/webhooks/{stripe|paypal|razorpay}
│  (raw body + signature header)
▼
WebhookService.process()
├─ verifyWebhookSignature() → 401 if invalid
├─ Idempotency: check webhookEventRepository
└─ Update Payment status from webhook event type
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [PaymentGatewayProvider Strategy Pattern](#1-paymentgatewayprovider-strategy-pattern)
   - [Stripe Provider](#2-stripe-provider)
   - [PayPal Provider](#3-paypal-provider)
   - [Razorpay Provider](#4-razorpay-provider)
   - [Idempotency Keys](#5-idempotency-keys)
   - [Webhook Signature Verification](#6-webhook-signature-verification)
   - [@Retryable on Provider Failures](#7-retryable-on-provider-failures)
   - [Refunds](#8-refunds)
   - [Payment Audit Record](#9-payment-audit-record)
   - [Micrometer Metrics](#10-micrometer-metrics)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `stripe-java` | Stripe SDK — `PaymentIntent`, `Refund`, `Webhook.constructEvent()` |
| `paypal-core` + `rest-api-sdk` | PayPal v1 SDK — `Payment`, `Sale.refund()` |
| `razorpay-java` | Razorpay SDK — `RazorpayClient`, `Order`, `Utility.verifyWebhookSignature()` |
| `spring-retry` + `spring-aspects` | `@Retryable` on provider failures |
| `spring-boot-starter-data-jpa` | `Payment`, `Refund`, `WebhookEvent` audit entities |
| H2 / PostgreSQL | In-memory (dev) / PostgreSQL (prod) |
| Micrometer + Prometheus | `payment.success.total`, `payment.failure.total`, `payment.duration` |

---

## Project Structure

```
23-spring-payment-gateway/
└── src/main/java/com/paymentgateway/
    ├── config/
    │   ├── AppConfig.java              # @EnableAsync, @EnableRetry
    │   ├── PaymentProperties.java      # @ConfigurationProperties app.payment.*
    │   └── PaymentHealthIndicator.java # HealthIndicator: provider.isHealthy()
    ├── controller/
    │   ├── PaymentController.java      # /api/payments CRUD
    │   ├── RefundController.java       # /api/refunds
    │   └── WebhookController.java      # /api/webhooks/{stripe|paypal|razorpay}
    ├── domain/
    │   ├── Payment.java                # JPA entity: amount, currency, status, providerPaymentId
    │   ├── PaymentProvider.java        # Enum: STRIPE, PAYPAL, RAZORPAY, MOCK
    │   ├── PaymentStatus.java          # PENDING, PROCESSING, SUCCEEDED, FAILED, REFUNDED
    │   ├── PaymentMethod.java          # CARD, BANK_TRANSFER, WALLET, UPI
    │   ├── Refund.java                 # JPA entity: amount, reason, providerRefundId
    │   ├── RefundStatus.java           # PENDING, SUCCEEDED, FAILED
    │   └── WebhookEvent.java           # JPA entity: raw payload, eventType, processed
    ├── provider/
    │   ├── PaymentGatewayProvider.java # Strategy interface
    │   ├── StripePaymentProvider.java  # @ConditionalOnProperty(provider=STRIPE)
    │   ├── PayPalPaymentProvider.java  # @ConditionalOnProperty(provider=PAYPAL)
    │   ├── RazorpayPaymentProvider.java # @ConditionalOnProperty(provider=RAZORPAY)
    │   ├── MockPaymentProvider.java    # @ConditionalOnProperty(provider=MOCK) [default]
    │   ├── ProviderPaymentResult.java  # providerPaymentId, clientSecret, redirectUrl
    │   └── ProviderPaymentStatus.java  # SUCCEEDED | PENDING | FAILED
    └── service/
        ├── PaymentService.java         # Core: idempotency, retry, lifecycle
        ├── RefundService.java          # Refund with amount validation
        ├── WebhookService.java         # Signature verify + event routing
        ├── AsyncPaymentService.java    # @Async("paymentExecutor")
        └── ScheduledPaymentService.java # @Scheduled: expire timed-out pending payments
```

---

## Core Concepts

### 1. PaymentGatewayProvider Strategy Pattern

```java
public interface PaymentGatewayProvider {
    ProviderPaymentResult createPayment(PaymentRequest request);
    String refund(String providerPaymentId, BigDecimal amount, String currency, String reason);
    ProviderPaymentStatus getPaymentStatus(String providerPaymentId);
    boolean verifyWebhookSignature(String rawPayload, String signature, String secret);
    PaymentProvider providerName();
    boolean isHealthy();
}
```

One bean active per deployment, selected by `app.payment.provider`:
- `STRIPE` → `StripePaymentProvider`
- `PAYPAL` → `PayPalPaymentProvider`
- `RAZORPAY` → `RazorpayPaymentProvider`
- `MOCK` → `MockPaymentProvider` (default — no real API calls)

---

### 2. Stripe Provider

```java
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "STRIPE")
public class StripePaymentProvider implements PaymentGatewayProvider {

    @PostConstruct
    public void init() {
        Stripe.apiKey = props.getStripeSecretKey();
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        // Stripe amounts are in smallest currency unit (cents for USD)
        long amountInCents = request.amount()
            .multiply(BigDecimal.valueOf(100))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact();

        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
            .setAmount(amountInCents)
            .setCurrency(request.currency().toLowerCase())
            .setDescription(request.description())
            .setReceiptEmail(request.customerEmail())
            .addPaymentMethodType("card")
            .build();

        PaymentIntent intent = PaymentIntent.create(params);
        // clientSecret is returned to client for frontend confirmation (Stripe.js)
        return ProviderPaymentResult.success(intent.getId(), intent.getClientSecret(), null);
    }

    @Override
    public String refund(String providerPaymentId, BigDecimal amount, String currency, String reason) {
        RefundCreateParams params = RefundCreateParams.builder()
            .setPaymentIntent(providerPaymentId)
            .setAmount(amount.multiply(BigDecimal.valueOf(100)).longValueExact())
            .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
            .build();
        Refund refund = Refund.create(params);
        return refund.getId();
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
        try {
            Webhook.constructEvent(rawPayload, signature, secret);
            return true;
        } catch (SignatureVerificationException e) {
            return false;
        }
    }
}
```

**Stripe two-step flow:**
1. Backend creates `PaymentIntent` → returns `clientSecret`
2. Frontend uses `Stripe.js` with `clientSecret` to confirm card details
3. Stripe calls webhook `payment_intent.succeeded`

---

### 3. PayPal Provider

```java
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "PAYPAL")
public class PayPalPaymentProvider implements PaymentGatewayProvider {

    @PostConstruct
    void init() {
        OAuthTokenCredential tokenCredential = new OAuthTokenCredential(
            props.getPaypalClientId(), props.getPaypalClientSecret(), sdkConfig());
        APIContext context = new APIContext(
            props.getPaypalClientId(), props.getPaypalClientSecret(), props.getPaypalMode());
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        // Create PayPal order with redirect URLs
        com.paypal.api.payments.Payment payment = new com.paypal.api.payments.Payment()
            .setIntent("sale")
            .setPayer(new Payer().setPaymentMethod("paypal"))
            .setTransactions(List.of(createTransaction(request)))
            .setRedirectUrls(new RedirectUrls()
                .setReturnUrl(props.getPaypalReturnUrl())
                .setCancelUrl(props.getPaypalCancelUrl()));

        payment.create(apiContext);
        // Return approval URL for redirect
        String approvalUrl = payment.getLinks().stream()
            .filter(l -> "approval_url".equals(l.getRel()))
            .findFirst()
            .map(Links::getHref)
            .orElseThrow();
        return ProviderPaymentResult.redirect(payment.getId(), approvalUrl);
    }
}
```

**PayPal redirect flow:**
1. Backend creates payment → returns `approvalUrl`
2. Redirect user to PayPal for approval
3. PayPal redirects back to `returnUrl` with `paymentId` + `PayerID`
4. Backend calls `execute(paymentId, payerId)` to complete

---

### 4. Razorpay Provider

```java
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "RAZORPAY")
public class RazorpayPaymentProvider implements PaymentGatewayProvider {

    private RazorpayClient client;

    @PostConstruct
    void init() {
        client = new RazorpayClient(props.getRazorpayKeyId(), props.getRazorpayKeySecret());
    }

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        // Razorpay amounts are in paise (1 INR = 100 paise)
        JSONObject options = new JSONObject();
        options.put("amount", request.amount().multiply(BigDecimal.valueOf(100)).intValue());
        options.put("currency", request.currency());
        options.put("receipt", request.idempotencyKey());
        options.put("notes", new JSONObject().put("description", request.description()));

        Order order = client.orders.create(options);
        return ProviderPaymentResult.success(order.get("id"), null, null);
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
        // Razorpay uses HMAC-SHA256 of raw body with webhook secret
        return RazorpayClient.validateWebhookSignature(rawPayload, signature, secret);
    }
}
```

---

### 5. Idempotency Keys

Prevents double-charging when a client retries after a network timeout:

```java
@Retryable(retryFor = PaymentProviderException.class, maxAttempts = 3)
public PaymentResponse initiatePayment(PaymentRequest request) {
    // Check idempotency key FIRST — before calling the payment provider
    if (request.idempotencyKey() != null) {
        Optional<Payment> existing =
            paymentRepository.findByIdempotencyKey(request.idempotencyKey());

        if (existing.isPresent()) {
            paymentDuplicateCounter.increment();
            log.info("Duplicate request: idempotencyKey={}", request.idempotencyKey());
            return PaymentResponse.from(existing.get());  // return cached result
        }
    }
    // Proceed with new payment...
}
```

**Client-side usage:**
```bash
curl -X POST /api/payments \
  -H "X-Idempotency-Key: order-12345-attempt-1" \
  -d '{"amount":99.99,"currency":"USD"}'
```

Sending the same `X-Idempotency-Key` again returns the same response without
charging the customer again — safe to retry on network failures.

---

### 6. Webhook Signature Verification

Webhooks arrive at provider-specific endpoints. Raw body must be read before any
JSON parsing (signature is over the raw bytes):

```java
@PostMapping("/stripe")
public ResponseEntity<Map<String, String>> stripeWebhook(
    HttpServletRequest request,
    @RequestHeader("Stripe-Signature") String signature) throws IOException {

    // Read raw body — must not be parsed by Spring yet
    String rawBody = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

    WebhookPayload payload = new WebhookPayload(rawBody, signature, eventType, null);
    boolean processed = webhookService.process(payload, PaymentProvider.STRIPE);

    return processed
        ? ResponseEntity.ok(Map.of("status", "processed"))
        : ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("status", "rejected"));
}
```

In `WebhookService`:
```java
public boolean process(WebhookPayload payload, PaymentProvider providerName) {
    // 1. Verify signature
    boolean valid = provider.verifyWebhookSignature(
        payload.rawBody(), payload.signature(), props.getWebhookSecret());
    if (!valid) {
        log.warn("Invalid webhook signature from {}", providerName);
        return false;  // caller returns 422
    }

    // 2. Idempotency — skip already-processed events
    String eventId = extractEventId(payload);
    if (webhookEventRepository.existsByProviderEventId(eventId)) {
        log.info("Duplicate webhook event {} — skipping", eventId);
        return true;
    }

    // 3. Persist event
    WebhookEvent event = new WebhookEvent(eventId, providerName, payload.eventType(), payload.rawBody());
    webhookEventRepository.save(event);

    // 4. Route by event type
    switch (payload.eventType()) {
        case "payment_intent.succeeded" -> markPaymentSucceeded(extractPaymentId(payload));
        case "payment_intent.payment_failed" -> markPaymentFailed(extractPaymentId(payload));
        case "charge.refunded" -> markRefundSucceeded(extractRefundId(payload));
    }
    return true;
}
```

---

### 7. `@Retryable` on Provider Failures

```java
@Retryable(
    retryFor = PaymentProviderException.class,
    maxAttempts = 3,
    backoff = @Backoff(delay = 1000, multiplier = 2)  // 1s → 2s → 4s
)
public PaymentResponse initiatePayment(PaymentRequest request) {
    ...
}
```

Only `PaymentProviderException` (network/API errors) is retried — not
`DuplicatePaymentException` or `PaymentStateException` (those are not transient).

---

### 8. Refunds

Refund validation prevents over-refunding:

```java
@Transactional
public RefundResponse initiateRefund(String paymentId, RefundRequest request) {
    Payment payment = getPayment(paymentId);

    if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
        throw new PaymentStateException("Can only refund SUCCEEDED payments");
    }

    BigDecimal alreadyRefunded = refundRepository.sumSucceededRefunds(paymentId);
    BigDecimal available = payment.getAmount().subtract(alreadyRefunded);

    if (request.amount().compareTo(available) > 0) {
        throw new RefundAmountExceededException(
            "Refund amount %s exceeds available %s".formatted(request.amount(), available));
    }

    Refund refund = new Refund(payment, request.amount(), request.reason());
    refundRepository.save(refund);

    String providerRefundId = provider.refund(
        payment.getProviderPaymentId(), request.amount(), payment.getCurrency(), request.reason());

    refund.setProviderRefundId(providerRefundId);
    refund.setStatus(RefundStatus.SUCCEEDED);
    if (alreadyRefunded.add(request.amount()).compareTo(payment.getAmount()) == 0) {
        payment.setStatus(PaymentStatus.REFUNDED);  // fully refunded
    }
    return RefundResponse.from(refund);
}
```

---

### 9. Payment Audit Record

```java
@Entity
@Table(name = "payments")
public class Payment {
    @Id private String id;                               // UUID
    private String idempotencyKey;                       // client-provided unique key
    private BigDecimal amount;
    private String currency;
    @Enumerated(EnumType.STRING) private PaymentStatus status;    // PENDING → SUCCEEDED
    @Enumerated(EnumType.STRING) private PaymentProvider provider; // STRIPE, PAYPAL
    @Enumerated(EnumType.STRING) private PaymentMethod paymentMethod;
    private String providerPaymentId;   // Stripe PaymentIntent ID / PayPal order ID
    private String providerClientSecret; // returned to frontend for Stripe.js
    private String redirectUrl;          // PayPal approval URL
    private String customerEmail;
    private String description;
    private String failureCode;          // Stripe decline code
    private String failureReason;        // human-readable failure message
    private Instant createdAt;
    private Instant processedAt;
    private Instant failedAt;
}
```

---

### 10. Micrometer Metrics

```java
this.paymentSuccessCounter = Counter.builder("payment.success.total")
    .tag("provider", provider.providerName().name())
    .register(meterRegistry);

this.paymentTimer = Timer.builder("payment.duration")
    .tag("provider", provider.providerName().name())
    .register(meterRegistry);

// Record both success path and timer
return paymentTimer.record(() -> {
    doProcess(payment, request);
    paymentSuccessCounter.increment();
    return PaymentResponse.from(payment);
});
```

---

## REST API Reference

**Base URL:** `http://localhost:8080`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/payments` | Initiate a payment |
| `GET` | `/api/payments/{id}` | Get payment by ID |
| `GET` | `/api/payments` | Paginated payment list |
| `GET` | `/api/payments/stats` | Payment counts by status |
| `POST` | `/api/refunds` | Issue a refund |
| `GET` | `/api/refunds/{id}` | Get refund by ID |
| `POST` | `/api/webhooks/stripe` | Stripe webhook endpoint |
| `POST` | `/api/webhooks/paypal` | PayPal webhook endpoint |
| `POST` | `/api/webhooks/razorpay` | Razorpay webhook endpoint |

### Example Requests

```bash
# Initiate payment (MOCK provider — no real charge)
curl -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "X-Idempotency-Key: order-42-attempt-1" \
  -d '{
    "amount": 99.99,
    "currency": "USD",
    "customerEmail": "user@example.com",
    "description": "Order #42",
    "paymentMethod": "CARD"
  }'

# Issue refund
curl -X POST http://localhost:8080/api/refunds \
  -H "Content-Type: application/json" \
  -d '{
    "paymentId": "abc-uuid",
    "amount": 50.00,
    "reason": "Customer requested partial refund"
  }'

# Simulate Stripe webhook (for testing)
curl -X POST http://localhost:8080/api/webhooks/stripe \
  -H "Content-Type: application/json" \
  -H "Stripe-Signature: t=1234,v1=mock-sig" \
  -d '{"type":"payment_intent.succeeded","data":{"object":{"id":"pi_xxx"}}}'
```

---

## Running the Application

### Mock Provider (no credentials needed)

```bash
cd 23-spring-payment-gateway
./mvnw spring-boot:run
```

### With Stripe (test mode)

```bash
STRIPE_SECRET_KEY=sk_test_xxx \
  ./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--app.payment.provider=STRIPE"
```

Use Stripe's [test card numbers](https://stripe.com/docs/testing): `4242424242424242`

---

## Configuration Reference

```yaml
app:
  payment:
    provider: MOCK                 # STRIPE | PAYPAL | RAZORPAY | MOCK

    # Stripe
    stripe-secret-key: ${STRIPE_SECRET_KEY:sk_test_xxx}
    stripe-webhook-secret: ${STRIPE_WEBHOOK_SECRET:whsec_xxx}

    # PayPal
    paypal-client-id: ${PAYPAL_CLIENT_ID:}
    paypal-client-secret: ${PAYPAL_CLIENT_SECRET:}
    paypal-mode: sandbox           # sandbox | live
    paypal-return-url: http://localhost:8080/api/payments/paypal/return
    paypal-cancel-url: http://localhost:8080/api/payments/paypal/cancel

    # Razorpay
    razorpay-key-id: ${RAZORPAY_KEY_ID:}
    razorpay-key-secret: ${RAZORPAY_KEY_SECRET:}
    razorpay-webhook-secret: ${RAZORPAY_WEBHOOK_SECRET:}

    # Resilience
    max-retry-attempts: 3
    retry-delay-minutes: 5
    payment-timeout-minutes: 30
    idempotency-cache-ttl-minutes: 60
    webhook-retry-attempts: 3
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Strategy + `@ConditionalOnProperty` | Provider classes | `PaymentService` depends only on `PaymentGatewayProvider` interface — no Stripe/PayPal/Razorpay imports in service layer |
| Idempotency keys | `PaymentService.java` | Check DB before calling provider — if same key exists, return cached result; prevents double charges on retries |
| Stripe amounts in cents | `StripePaymentProvider.java` | `amount * 100` — Stripe uses smallest currency unit; use `BigDecimal` with `RoundingMode.HALF_UP` |
| Stripe two-step flow | `StripePaymentProvider.java` | Backend creates `PaymentIntent` → returns `clientSecret` → frontend uses `Stripe.js` to confirm card |
| Raw webhook body | `WebhookController.java` | Must read `request.getInputStream()` before Spring parses JSON — signature is HMAC over raw bytes |
| Webhook idempotency | `WebhookService.java` | Persist `providerEventId` in DB; skip if already processed — providers may deliver webhooks multiple times |
| Refund over-charge prevention | `RefundService.java` | Sum existing refunds; compare `request.amount` against `payment.amount - alreadyRefunded` |
| `@Retryable` selectivity | `PaymentService.java` | `retryFor = PaymentProviderException.class` — only retry transient errors; don't retry `DuplicatePaymentException` |
| Micrometer Timer | `PaymentService.java` | `paymentTimer.record(Supplier)` — measures both success and failure paths; tagged with provider name |
| PayPal redirect flow | `PayPalPaymentProvider.java` | Returns `redirectUrl` (approvalUrl) — backend must redirect browser; differs from Stripe's embedded JS flow |
