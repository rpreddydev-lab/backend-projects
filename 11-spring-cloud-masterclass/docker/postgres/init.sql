-- PostgreSQL init script (runs on first start)
-- In production, use Flyway or Liquibase for migrations

CREATE DATABASE cloudmasterclass;

-- Enable uuid extension for UUID primary keys (optional)
\c cloudmasterclass;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
