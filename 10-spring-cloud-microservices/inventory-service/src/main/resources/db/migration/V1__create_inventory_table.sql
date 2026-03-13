CREATE TABLE inventory (
    id                  BIGSERIAL PRIMARY KEY,
    product_code        VARCHAR(100) NOT NULL UNIQUE,
    product_name        VARCHAR(255) NOT NULL,
    available_quantity  INTEGER NOT NULL DEFAULT 0 CHECK (available_quantity >= 0),
    reserved_quantity   INTEGER NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    version             BIGINT NOT NULL DEFAULT 0
);

INSERT INTO inventory (product_code, product_name, available_quantity) VALUES
  ('WIDGET-A',  'Premium Widget A',   150),
  ('WIDGET-B',  'Standard Widget B',   75),
  ('GADGET-X',  'Gadget X Pro',        40),
  ('GADGET-Y',  'Gadget Y Lite',        8),
  ('COMPONENT-1','Core Component 1',  200);
