package com.fileupload.controller;

import com.fileupload.dto.ChunkUploadResponse;
import com.fileupload.dto.UploadResponse;
import com.fileupload.service.FileService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Handles all file upload endpoints:
 * <ul>
 *   <li>POST /api/files                  — single multipart upload</li>
 *   <li>POST /api/files/multiple         — batch multipart upload</li>
 *   <li>POST /api/files/chunked/initiate — initiate a resumable upload</li>
 *   <li>POST /api/files/{id}/chunks      — upload one chunk (Content-Range)</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/files")
public class FileUploadController {

    private final FileService fileService;

    public FileUploadController(FileService fileService) {
        this.fileService = fileService;
    }

    /**
     * Single file upload.
     *
     * <pre>
     * POST /api/files
     * Content-Type: multipart/form-data
     *
     * file     = binary file part
     * ownerId  = optional owner identifier
     * category = optional category tag
     * </pre>
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> uploadFile(
        @RequestPart("file") MultipartFile file,
        @RequestParam(value = "ownerId",  required = false, defaultValue = "anonymous") String ownerId,
        @RequestParam(value = "category", required = false, defaultValue = "general") String category) {

        UploadResponse response = fileService.uploadFile(file, ownerId, category);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Batch / multiple file upload (processes in parallel via @Async).
     *
     * <pre>
     * POST /api/files/multiple
     * Content-Type: multipart/form-data
     *
     * files[]  = one or more file parts
     * ownerId  = optional
     * category = optional
     * </pre>
     */
    @PostMapping(value = "/multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CompletableFuture<ResponseEntity<List<UploadResponse>>> uploadMultiple(
        @RequestPart("files") List<MultipartFile> files,
        @RequestParam(value = "ownerId",  required = false, defaultValue = "anonymous") String ownerId,
        @RequestParam(value = "category", required = false, defaultValue = "general") String category) {

        return fileService.uploadMultiple(files, ownerId, category)
            .thenApply(results -> ResponseEntity.status(HttpStatus.CREATED).body(results));
    }

    /**
     * Initiates a resumable / chunked upload session.
     * Returns the {@code fileId} that subsequent chunk requests must use.
     *
     * <pre>
     * POST /api/files/chunked/initiate
     * Content-Type: application/json
     *
     * {
     *   "filename":    "video.mp4",
     *   "contentType": "video/mp4",
     *   "ownerId":     "user123",
     *   "category":    "videos"
     * }
     * </pre>
     */
    @PostMapping("/chunked/initiate")
    public ResponseEntity<ChunkInitiateResponse> initiateChunkedUpload(
        @RequestParam("filename")    String filename,
        @RequestParam("contentType") String contentType,
        @RequestParam(value = "ownerId",  required = false, defaultValue = "anonymous") String ownerId,
        @RequestParam(value = "category", required = false, defaultValue = "general") String category) {

        String fileId = fileService.initiateChunkedUpload(filename, contentType, ownerId, category);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(new ChunkInitiateResponse(fileId, "Chunked upload initiated. Use POST /api/files/" + fileId + "/chunks to upload chunks."));
    }

    /**
     * Uploads a single chunk of a resumable upload.
     *
     * <pre>
     * POST /api/files/{id}/chunks
     * Content-Range: bytes 0-1048575/10485760
     * Content-Type:  video/mp4
     * [binary chunk data in body]
     * </pre>
     */
    @PostMapping("/{id}/chunks")
    public ResponseEntity<ChunkUploadResponse> uploadChunk(
        @PathVariable("id") String fileId,
        @RequestHeader("Content-Range") String contentRange,
        @RequestBody byte[] chunkData) {

        long[] range = parseContentRange(contentRange);
        long rangeStart = range[0];
        long rangeEnd   = range[1];
        long totalSize  = range[2];

        ChunkUploadResponse response = fileService.uploadChunk(
            fileId, new ByteArrayInputStream(chunkData), rangeStart, rangeEnd, totalSize);

        HttpStatus status = response.complete() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(response);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Parses {@code bytes start-end/total} into {@code [start, end, total]}. */
    private long[] parseContentRange(String header) {
        // Format: bytes <start>-<end>/<total>   or   bytes <start>-<end>/*
        try {
            String value = header.trim().replaceFirst("^(?i)bytes\\s+", "");
            String[] parts = value.split("[/\\-]");
            long start = Long.parseLong(parts[0].trim());
            long end   = Long.parseLong(parts[1].trim());
            long total = parts[2].trim().equals("*") ? -1 : Long.parseLong(parts[2].trim());
            return new long[]{start, end, total};
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                "Invalid Content-Range header '" + header + "'. Expected format: bytes <start>-<end>/<total>");
        }
    }

    /** Simple inline response record for the initiate endpoint. */
    public record ChunkInitiateResponse(String fileId, String message) {}
}
