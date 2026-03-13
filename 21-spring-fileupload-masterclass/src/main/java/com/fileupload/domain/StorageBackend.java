package com.fileupload.domain;

/**
 * Physical storage backend where the file content is persisted.
 */
public enum StorageBackend {

    /** Local filesystem — {@code app.storage.local.root-dir}. */
    LOCAL,

    /** AWS S3 (or LocalStack in dev/test). */
    S3
}
