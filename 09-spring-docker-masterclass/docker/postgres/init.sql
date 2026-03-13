-- =============================================================
--  docker/postgres/init.sql
--  Runs once when the PostgreSQL container is first created.
--  Docker concept: Files in /docker-entrypoint-initdb.d/ are
--  executed automatically by the official postgres image.
-- =============================================================

-- Create the database if it doesn't exist (already created by POSTGRES_DB env var)
-- Create a read-only user for monitoring/reporting
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'readonly_user') THEN
        CREATE ROLE readonly_user WITH LOGIN PASSWORD 'readonly_pass';
        GRANT CONNECT ON DATABASE productsdb TO readonly_user;
        GRANT USAGE ON SCHEMA public TO readonly_user;
        ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO readonly_user;
    END IF;
END
$$;

-- Optional: create extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;
