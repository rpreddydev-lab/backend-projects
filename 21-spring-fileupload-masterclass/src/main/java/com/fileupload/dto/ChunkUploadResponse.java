package com.fileupload.dto;

/**
 * Response for a chunked upload operation.
 */
public record ChunkUploadResponse(
    String fileId,
    long bytesReceived,
    long totalSize,
    boolean complete,
    String message
) {}
