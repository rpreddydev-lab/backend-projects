-- =============================================================
--  data.sql  –  Seed data loaded on startup (local + docker)
--  H2 / PostgreSQL compatible
-- =============================================================

INSERT INTO products (name, description, price, stock, active, created_at, updated_at)
VALUES
  ('Docker for Developers Book',    'Master Docker from scratch',         29.99, 150, true, NOW(), NOW()),
  ('Spring Boot in Action',         'Practical Spring Boot guide',        34.99, 200, true, NOW(), NOW()),
  ('Kubernetes Up and Running',     'Container orchestration deep-dive',  39.99,  80, true, NOW(), NOW()),
  ('Microservices Patterns',        'Patterns for distributed systems',   44.99, 120, true, NOW(), NOW()),
  ('Clean Code',                    'Writing maintainable code',          24.99, 300, true, NOW(), NOW())
ON CONFLICT DO NOTHING;
