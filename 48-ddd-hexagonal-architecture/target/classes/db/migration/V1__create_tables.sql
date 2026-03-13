-- Orders table (aggregate root)
CREATE TABLE orders (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id   VARCHAR(100) NOT NULL,
    status        VARCHAR(50)  NOT NULL DEFAULT 'PENDING',
    total_amount  DECIMAL(19,2) NOT NULL DEFAULT 0.00,
    currency      VARCHAR(10)  NOT NULL DEFAULT 'USD',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Order line items
CREATE TABLE order_items (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    product_id  VARCHAR(100) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    quantity    INT          NOT NULL,
    unit_price  DECIMAL(19,2) NOT NULL,
    currency    VARCHAR(10)  NOT NULL DEFAULT 'USD',
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id)
);

-- Domain events outbox (transactional outbox pattern)
CREATE TABLE domain_event_outbox (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aggregate_id  VARCHAR(100) NOT NULL,
    event_type    VARCHAR(255) NOT NULL,
    payload       TEXT         NOT NULL,
    published     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
