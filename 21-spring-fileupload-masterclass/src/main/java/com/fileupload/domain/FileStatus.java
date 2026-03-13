package com.fileupload.domain;

/**
 * Lifecycle status of an uploaded file.
 *
 * <pre>
 * UPLOADING ──► PROCESSING ──► AVAILABLE ──► DELETED
 *                    │
 *                    └──► FAILED
 *                    └──► QUARANTINED  (virus scan failed)
 * </pre>
 */
public enum FileStatus {

    /** Chunked upload in progress — not yet fully received. */
    UPLOADING,

    /** File received; async post-processing running (virus scan, thumbnail, etc.). */
    PROCESSING,

    /** File is fully available for download. */
    AVAILABLE,

    /** Upload or processing failed. */
    FAILED,

    /** Virus scan flagged the file — quarantined, not downloadable. */
    QUARANTINED,

    /** Soft-deleted — pending physical removal by scheduled cleanup job. */
    DELETED
}
