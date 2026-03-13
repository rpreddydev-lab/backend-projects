package com.fileupload.storage;

import java.io.InputStream;
import java.util.Optional;

/**
 * Storage backend abstraction.
 *
 * <p>Implementations:
 * <ul>
 *   <li>{@link LocalStorageService} — writes to local filesystem</li>
 *   <li>{@link S3StorageService} — writes to AWS S3 (or LocalStack)</li>
 * </ul>
 *
 * <p>The active implementation is selected via {@code app.storage.active: LOCAL|S3}.
 */
public interface StorageService {

    /**
     * Store bytes from the given stream under the given storage key.
     *
     * @param storageKey    unique path/key in the backend (UUID-based)
     * @param inputStream   content to write
     * @param contentType   MIME type
     * @param sizeBytes     content length, or -1 if unknown (stream will be fully consumed)
     * @return the resolved storage key (may differ from input for backends that transform it)
     */
    String store(String storageKey, InputStream inputStream, String contentType, long sizeBytes);

    /**
     * Append a chunk to an in-progress chunked upload.
     *
     * @param storageKey    key for the partial file
     * @param chunk         bytes of this chunk
     * @param rangeStart    byte offset of this chunk (0-based)
     * @param rangeEnd      inclusive last byte of this chunk
     * @param totalSize     declared total file size, or -1 if unknown
     */
    void storeChunk(String storageKey, InputStream chunk, long rangeStart, long rangeEnd, long totalSize);

    /**
     * Open a stream to read the full file content.
     *
     * @param storageKey key of the file to retrieve
     * @return input stream; caller must close it
     */
    InputStream retrieve(String storageKey);

    /**
     * Open a stream to read a byte range (for HTTP 206 Partial Content).
     *
     * @param storageKey  key of the file
     * @param rangeStart  first byte (inclusive, 0-based)
     * @param rangeEnd    last byte (inclusive), or -1 for "to end of file"
     * @return partial input stream
     */
    InputStream retrieveRange(String storageKey, long rangeStart, long rangeEnd);

    /**
     * Permanently delete the stored file bytes.
     *
     * @param storageKey key of the file to delete
     */
    void delete(String storageKey);

    /**
     * Check whether a file with this key exists in the backend.
     */
    boolean exists(String storageKey);

    /**
     * Return the size of a stored file in bytes, or empty if the key doesn't exist.
     */
    Optional<Long> getSize(String storageKey);

    /**
     * Generate a pre-signed URL for direct client access (S3 only).
     * Local storage returns empty.
     *
     * @param storageKey     key of the file
     * @param expiryMinutes  how many minutes the URL should be valid
     * @return pre-signed URL string, or empty for backends that don't support it
     */
    Optional<String> generatePresignedDownloadUrl(String storageKey, int expiryMinutes);

    /**
     * Generate a pre-signed URL for a direct client PUT upload (S3 only).
     * Returns empty for local storage.
     *
     * @param storageKey     key where the file will be uploaded
     * @param contentType    expected MIME type
     * @param expiryMinutes  URL validity
     */
    Optional<String> generatePresignedUploadUrl(String storageKey, String contentType, int expiryMinutes);
}
