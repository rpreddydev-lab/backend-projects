package com.idempotency.web;

import com.idempotency.dto.PaymentRequest;
import com.idempotency.dto.PaymentResponse;
import com.idempotency.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
public class PaymentController {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    private final PaymentService paymentService;

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> findAll() {
        return ResponseEntity.ok(paymentService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.findById(id));
    }

    /**
     * Process a payment with idempotency support.
     *
     * <p>Clients MUST provide an {@code Idempotency-Key} header (UUID).
     * Retrying with the same key returns the original response without re-processing.</p>
     */
    @PostMapping
    public ResponseEntity<?> processPayment(
            @RequestHeader(value = IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                    HttpStatus.BAD_REQUEST, "Idempotency-Key header is required");
            pd.setTitle("Missing Idempotency-Key");
            pd.setProperty("timestamp", Instant.now());
            return ResponseEntity.badRequest().body(pd);
        }

        PaymentService.IdempotencyResult result = paymentService.processPayment(idempotencyKey, request);

        HttpStatus status = result.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result.responseBody());
    }
}
