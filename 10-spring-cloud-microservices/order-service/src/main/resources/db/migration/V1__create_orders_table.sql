CREATE TABLE orders (
    id              BIGSERIAL PRIMARY KEY,
    order_reference VARCHAR(50)  NOT NULL UNIQUE,
    customer_id     VARCHAR(100) NOT NULL,
    product_code    VARCHAR(100) NOT NULL,
    product_name    VARCHAR(255) NOT NULL,
    quantity        INTEGER      NOT NULL CHECK (quantity > 0),
    unit_price      NUMERIC(12,2) NOT NULL,
    total_amount    NUMERIC(12,2) NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_customer ON orders (customer_id);
CREATE INDEX idx_orders_status   ON orders (status);
