-- =============================================================
-- V2__create_outbox_table.sql
-- Transactional Outbox Pattern table.
--
-- PROBLEM: When OrderService does:
--   1. orderRepository.save(order)     ← JPA / RDS
--   2. kafkaProducer.publish(event)    ← MSK (not in same transaction)
--
-- If step 2 fails after step 1 commits, the Kafka event is LOST.
-- The client thinks the order was created, but no downstream services
-- (inventory, notifications, etc.) ever receive the event.
--
-- SOLUTION — Transactional Outbox Pattern:
--   1. Within the SAME DB transaction, write both the order AND the outbox event.
--   2. A separate OutboxRelay thread polls the outbox table and publishes to Kafka.
--   3. On successful publish, the relay marks the outbox record as published.
--
-- This guarantees at-least-once event delivery with no dual-write risk.
-- For production, consider Debezium CDC to stream outbox via log-based capture.
-- =============================================================

CREATE TABLE IF NOT EXISTS outbox_events (
    id              BIGSERIAL       PRIMARY KEY,
    event_id        VARCHAR(36)     NOT NULL UNIQUE,  -- idempotency key
    aggregate_type  VARCHAR(50)     NOT NULL,          -- e.g. 'Order'
    aggregate_id    VARCHAR(36)     NOT NULL,          -- e.g. order_reference
    event_type      VARCHAR(100)    NOT NULL,          -- e.g. 'ORDER_CREATED'
    payload         TEXT            NOT NULL,          -- JSON serialized event
    topic           VARCHAR(100)    NOT NULL,          -- Kafka topic to publish to
    status          VARCHAR(20)     NOT NULL DEFAULT 'PENDING', -- PENDING | PUBLISHED | FAILED
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    published_at    TIMESTAMPTZ,
    retry_count     INTEGER         NOT NULL DEFAULT 0,
    last_error      TEXT
);

-- Index for the relay query: poll unpublished events in creation order
CREATE INDEX IF NOT EXISTS idx_outbox_status_created
    ON outbox_events (status, created_at)
    WHERE status = 'PENDING';

-- Index for idempotency checks
CREATE UNIQUE INDEX IF NOT EXISTS idx_outbox_event_id ON outbox_events (event_id);

COMMENT ON TABLE  outbox_events IS 'Transactional outbox — guarantees at-least-once Kafka delivery';
COMMENT ON COLUMN outbox_events.event_id    IS 'UUID — used as Kafka message key for idempotent consumers';
COMMENT ON COLUMN outbox_events.payload     IS 'Full OrderEvent serialized as JSON';
COMMENT ON COLUMN outbox_events.status      IS 'PENDING=not yet published, PUBLISHED=sent to Kafka, FAILED=max retries exceeded';
COMMENT ON COLUMN outbox_events.retry_count IS 'Number of publish attempts — relay gives up after 5';
