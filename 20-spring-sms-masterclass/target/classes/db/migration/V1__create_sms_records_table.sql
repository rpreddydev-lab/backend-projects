CREATE TABLE IF NOT EXISTS sms_records (
    id                  VARCHAR(36)    NOT NULL PRIMARY KEY,
    to_number           VARCHAR(20)    NOT NULL,
    from_number         VARCHAR(20),
    body                VARCHAR(1600)  NOT NULL,
    sms_type            VARCHAR(30)    NOT NULL,
    status              VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    provider            VARCHAR(20)    NOT NULL,
    provider_message_id VARCHAR(100),
    attempts            INTEGER        NOT NULL DEFAULT 0,
    max_attempts        INTEGER        NOT NULL DEFAULT 3,
    last_attempted_at   TIMESTAMPTZ,
    sent_at             TIMESTAMPTZ,
    delivered_at        TIMESTAMPTZ,
    failure_reason      VARCHAR(500),
    correlation_id      VARCHAR(100),
    otp_code            VARCHAR(10),
    otp_expires_at      TIMESTAMPTZ,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sms_status      ON sms_records (status);
CREATE INDEX IF NOT EXISTS idx_sms_to          ON sms_records (to_number);
CREATE INDEX IF NOT EXISTS idx_sms_created     ON sms_records (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sms_type        ON sms_records (sms_type);
CREATE INDEX IF NOT EXISTS idx_sms_correlation ON sms_records (correlation_id);
CREATE INDEX IF NOT EXISTS idx_sms_retryable   ON sms_records (status, attempts)
    WHERE status = 'FAILED';
