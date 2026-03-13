package com.paymentgateway.exception;

import com.paymentgateway.provider.PaymentProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(PaymentNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(PaymentNotFoundException ex, WebRequest request) {
        return buildProblem(HttpStatus.NOT_FOUND, "Payment Not Found", ex.getMessage(), request);
    }

    @ExceptionHandler(PaymentStateException.class)
    public ResponseEntity<ProblemDetail> handleStateError(PaymentStateException ex, WebRequest request) {
        return buildProblem(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid Payment State", ex.getMessage(), request);
    }

    @ExceptionHandler(RefundAmountExceededException.class)
    public ResponseEntity<ProblemDetail> handleRefundExceeded(RefundAmountExceededException ex, WebRequest request) {
        return buildProblem(HttpStatus.UNPROCESSABLE_ENTITY, "Refund Amount Exceeded", ex.getMessage(), request);
    }

    @ExceptionHandler(DuplicatePaymentException.class)
    public ResponseEntity<ProblemDetail> handleDuplicate(DuplicatePaymentException ex, WebRequest request) {
        return buildProblem(HttpStatus.CONFLICT, "Duplicate Payment", ex.getMessage(), request);
    }

    @ExceptionHandler(PaymentProviderException.class)
    public ResponseEntity<ProblemDetail> handleProviderError(PaymentProviderException ex, WebRequest request) {
        log.error("Payment provider error: {}", ex.getMessage(), ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());
        pd.setTitle("Payment Provider Error");
        pd.setType(URI.create("https://api.paymentgateway.com/errors/provider-error"));
        pd.setProperty("providerCode", ex.getProviderCode());
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(pd);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors()
            .stream().collect(Collectors.toMap(
                FieldError::getField,
                fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value",
                (a, b) -> a
            ));

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        pd.setTitle("Validation Error");
        pd.setType(URI.create("https://api.paymentgateway.com/errors/validation-error"));
        pd.setProperty("fieldErrors", fieldErrors);
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.badRequest().body(pd);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(Exception ex, WebRequest request) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        return buildProblem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error",
            "An unexpected error occurred", request);
    }

    private ResponseEntity<ProblemDetail> buildProblem(HttpStatus status, String title,
                                                        String detail, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        pd.setType(URI.create("https://api.paymentgateway.com/errors/" +
            title.toLowerCase().replace(" ", "-")));
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).body(pd);
    }
}
