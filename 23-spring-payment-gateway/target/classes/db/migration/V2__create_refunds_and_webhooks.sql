-- V2: Create refunds and webhook_events tables
CREATE TABLE IF NOT EXISTS refunds (
    id                  VARCHAR(36)     PRIMARY KEY,
    payment_id          VARCHAR(36)     NOT NULL REFERENCES payments(id),
    amount              NUMERIC(19,4)   NOT NULL,
    currency            VARCHAR(3)      NOT NULL,
    status              VARCHAR(20)     NOT NULL,
    provider_refund_id  VARCHAR(255),
    reason              VARCHAR(500),
    failure_reason      VARCHAR(500),
    processed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL
);

CREATE INDEX idx_refunds_payment_id        ON refunds (payment_id);
CREATE INDEX idx_refunds_status            ON refunds (status);
CREATE INDEX idx_refunds_provider_refund_id ON refunds (provider_refund_id);

CREATE TABLE IF NOT EXISTS webhook_events (
    id                  VARCHAR(36)     PRIMARY KEY,
    provider            VARCHAR(20)     NOT NULL,
    provider_event_id   VARCHAR(255)    UNIQUE,
    event_type          VARCHAR(100)    NOT NULL,
    payment_id          VARCHAR(36),
    raw_payload         TEXT            NOT NULL,
    signature           VARCHAR(500),
    processed           BOOLEAN         NOT NULL DEFAULT FALSE,
    signature_valid     BOOLEAN         NOT NULL DEFAULT FALSE,
    processing_error    VARCHAR(500),
    processing_attempts INT             NOT NULL DEFAULT 0,
    processed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL
);

CREATE INDEX idx_webhook_provider           ON webhook_events (provider);
CREATE INDEX idx_webhook_event_type         ON webhook_events (event_type);
CREATE INDEX idx_webhook_payment_id         ON webhook_events (payment_id);
CREATE INDEX idx_webhook_processed          ON webhook_events (processed);
CREATE INDEX idx_webhook_created_at         ON webhook_events (created_at DESC);
