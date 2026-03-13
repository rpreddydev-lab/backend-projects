CREATE TABLE account_events (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    aggregate_id   VARCHAR(36)  NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        CLOB         NOT NULL,
    sequence_no    BIGINT       NOT NULL,
    occurred_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_aggregate_seq UNIQUE (aggregate_id, sequence_no)
);

CREATE TABLE account_projections (
    id           VARCHAR(36)    PRIMARY KEY,
    owner_name   VARCHAR(255)   NOT NULL,
    balance      DECIMAL(19,2)  NOT NULL DEFAULT 0.00,
    status       VARCHAR(50)    NOT NULL DEFAULT 'ACTIVE',
    version      BIGINT         NOT NULL DEFAULT 0
);
