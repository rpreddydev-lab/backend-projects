-- V1__init_schema.sql
-- Users and roles tables for the advanced security demo

CREATE TABLE IF NOT EXISTS users (
    id       BIGSERIAL PRIMARY KEY,
    username VARCHAR(50)  NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email    VARCHAR(100) UNIQUE,
    enabled  BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    roles   VARCHAR(50) NOT NULL,
    PRIMARY KEY (user_id, roles)
);

-- Seed initial users (passwords are BCrypt-encoded 'password123' / 'admin123')
INSERT INTO users (username, password, email, enabled) VALUES
  ('alice', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'alice@example.com', TRUE),
  ('bob',   '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'bob@example.com',   TRUE),
  ('admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'admin@example.com',  TRUE);

INSERT INTO user_roles (user_id, roles)
SELECT id, 'ROLE_USER'      FROM users WHERE username = 'alice';
INSERT INTO user_roles (user_id, roles)
SELECT id, 'ROLE_MODERATOR' FROM users WHERE username = 'bob';
INSERT INTO user_roles (user_id, roles)
SELECT id, 'ROLE_ADMIN'     FROM users WHERE username = 'admin';
