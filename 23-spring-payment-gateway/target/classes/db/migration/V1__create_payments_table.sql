-- V1: Create payments table
CREATE TABLE IF NOT EXISTS payments (
    id                  VARCHAR(36)     PRIMARY KEY,
    amount              NUMERIC(19,4)   NOT NULL,
    currency            VARCHAR(3)      NOT NULL,
    status              VARCHAR(30)     NOT NULL,
    provider            VARCHAR(20)     NOT NULL,
    payment_method      VARCHAR(30),
    provider_payment_id VARCHAR(255),
    client_secret       VARCHAR(500),
    idempotency_key     VARCHAR(100)    UNIQUE,
    order_id            VARCHAR(100),
    customer_email      VARCHAR(255),
    customer_name       VARCHAR(100),
    customer_phone      VARCHAR(20),
    description         VARCHAR(500),
    approval_url        VARCHAR(500),
    return_url          VARCHAR(500),
    cancel_url          VARCHAR(500),
    refunded_amount     NUMERIC(19,4)   NOT NULL DEFAULT 0,
    attempts            INT             NOT NULL DEFAULT 0,
    max_attempts        INT             NOT NULL DEFAULT 3,
    failure_reason      VARCHAR(1000),
    failure_code        VARCHAR(100),
    authorized_at       TIMESTAMPTZ,
    captured_at         TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    failed_at           TIMESTAMPTZ,
    expires_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL,
    metadata            TEXT
);

CREATE INDEX idx_payments_status         ON payments (status);
CREATE INDEX idx_payments_provider       ON payments (provider);
CREATE INDEX idx_payments_customer_email ON payments (customer_email);
CREATE INDEX idx_payments_order_id       ON payments (order_id);
CREATE INDEX idx_payments_created_at     ON payments (created_at DESC);
CREATE UNIQUE INDEX idx_payments_idempotency_key ON payments (idempotency_key) WHERE idempotency_key IS NOT NULL;
-- Partial index for retry jobs
CREATE INDEX idx_payments_retryable ON payments (status, attempts, max_attempts)
    WHERE status IN ('FAILED', 'PROCESSING');
