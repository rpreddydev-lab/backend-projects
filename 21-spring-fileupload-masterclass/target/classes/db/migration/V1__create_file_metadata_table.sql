-- V1__create_file_metadata_table.sql
-- Flyway migration: initial schema for file upload masterclass.

CREATE TABLE IF NOT EXISTS file_metadata (
    id                  VARCHAR(36)     NOT NULL,
    original_filename   VARCHAR(512)    NOT NULL,
    storage_key         VARCHAR(512)    NOT NULL,
    content_type        VARCHAR(128)    NOT NULL,
    size_bytes          BIGINT          NOT NULL DEFAULT -1,
    checksum_sha256     VARCHAR(64),
    storage_backend     VARCHAR(16)     NOT NULL,
    status              VARCHAR(16)     NOT NULL DEFAULT 'UPLOADING',
    bucket_or_directory VARCHAR(256),
    owner_id            VARCHAR(128),
    category            VARCHAR(64),
    download_count      BIGINT          NOT NULL DEFAULT 0,
    bytes_received      BIGINT          NOT NULL DEFAULT 0,
    expires_at          TIMESTAMPTZ,
    failure_reason      VARCHAR(512),
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL,

    CONSTRAINT pk_file_metadata PRIMARY KEY (id),
    CONSTRAINT uq_file_metadata_storage_key UNIQUE (storage_key)
);

CREATE INDEX idx_file_metadata_owner   ON file_metadata (owner_id);
CREATE INDEX idx_file_metadata_status  ON file_metadata (status);
CREATE INDEX idx_file_metadata_created ON file_metadata (created_at);
CREATE INDEX idx_file_metadata_expires ON file_metadata (expires_at) WHERE expires_at IS NOT NULL;
