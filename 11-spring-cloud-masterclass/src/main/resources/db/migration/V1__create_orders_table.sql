-- =============================================================
-- V1__create_orders_table.sql
-- Initial schema: creates the orders table.
--
-- Flyway naming convention:
--   V{version}__{description}.sql
--   V = versioned (runs once, never repeated)
--   Each migration is run in version order on application startup.
--
-- This file runs for ALL environments (dev, staging, prod).
-- =============================================================

CREATE TABLE IF NOT EXISTS orders (
    id               BIGSERIAL       PRIMARY KEY,
    order_reference  VARCHAR(36)     NOT NULL UNIQUE,
    customer_id      VARCHAR(100)    NOT NULL,
    customer_email   VARCHAR(100)    NOT NULL,
    product_name     VARCHAR(100)    NOT NULL,
    quantity         INTEGER         NOT NULL CHECK (quantity > 0),
    unit_price       NUMERIC(10, 2)  NOT NULL CHECK (unit_price > 0),
    total_amount     NUMERIC(10, 2)  NOT NULL,
    invoice_s3_key   VARCHAR(500),
    status           VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    kafka_offset     BIGINT,
    sqs_message_id   VARCHAR(36),
    created_at       TIMESTAMPTZ     NOT NULL,
    updated_at       TIMESTAMPTZ     NOT NULL
);

-- Performance indexes — same as @Index annotations on the JPA entity
CREATE INDEX IF NOT EXISTS idx_orders_customer_id  ON orders (customer_id);
CREATE INDEX IF NOT EXISTS idx_orders_status       ON orders (status);
CREATE INDEX IF NOT EXISTS idx_orders_created_at   ON orders (created_at);

-- Partial index for the stuck-orders scheduled query
-- Speeds up: WHERE status = 'PROCESSING' AND updated_at < :threshold
CREATE INDEX IF NOT EXISTS idx_orders_processing_updated
    ON orders (updated_at)
    WHERE status = 'PROCESSING';

COMMENT ON TABLE  orders IS 'Core order entity — central domain object';
COMMENT ON COLUMN orders.order_reference  IS 'Immutable UUID assigned at creation, exposed to clients';
COMMENT ON COLUMN orders.invoice_s3_key   IS 'S3 object key for the invoice PDF (e.g. orders/{ref}/invoice.pdf)';
COMMENT ON COLUMN orders.kafka_offset     IS 'Kafka partition offset of the last event that modified this order';
COMMENT ON COLUMN orders.sqs_message_id   IS 'SQS MessageId that triggered the last processing step';
