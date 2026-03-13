package com.ratelimiting.api;

import com.ratelimiting.exception.RateLimitExceededException;
import com.ratelimiting.interceptor.RateLimitInterceptor;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RateLimitExceededException.class)
    public ProblemDetail handleRateLimitExceeded(RateLimitExceededException ex,
                                                  HttpServletResponse response) {
        log.warn("Rate limit exceeded: {}", ex.getMessage());
        response.setHeader(RateLimitInterceptor.HEADER_RETRY,
                String.valueOf(ex.getResult().getResetAfterSeconds()));
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        pd.setType(URI.create("urn:ratelimiting:too-many-requests"));
        pd.setTitle("Too Many Requests");
        pd.setProperty("retryAfterSeconds", ex.getResult().getResetAfterSeconds());
        pd.setProperty("limit", ex.getResult().getLimit());
        return pd;
    }
}
