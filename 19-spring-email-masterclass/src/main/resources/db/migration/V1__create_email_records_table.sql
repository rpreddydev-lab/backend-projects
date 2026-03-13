CREATE TABLE IF NOT EXISTS email_records (
    id               VARCHAR(36)   NOT NULL PRIMARY KEY,
    recipient        VARCHAR(320)  NOT NULL,
    cc_list          VARCHAR(1000),
    bcc_list         VARCHAR(1000),
    subject          VARCHAR(998)  NOT NULL,
    body_preview     VARCHAR(2000),
    email_type       VARCHAR(40)   NOT NULL,
    status           VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    attempts         INT           NOT NULL DEFAULT 0,
    max_attempts     INT           NOT NULL DEFAULT 3,
    last_attempted_at TIMESTAMPTZ,
    sent_at          TIMESTAMPTZ,
    failure_reason   VARCHAR(1000),
    template_name    VARCHAR(64),
    correlation_id   VARCHAR(64),
    has_attachments  BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_email_status     ON email_records (status);
CREATE INDEX IF NOT EXISTS idx_email_recipient  ON email_records (recipient);
CREATE INDEX IF NOT EXISTS idx_email_created_at ON email_records (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_email_type       ON email_records (email_type);
-- Partial index: only un-sent emails eligible for retry scheduling
CREATE INDEX IF NOT EXISTS idx_email_retry
    ON email_records (status, attempts, created_at)
    WHERE status IN ('FAILED');
