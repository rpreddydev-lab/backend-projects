package com.fileupload.controller;

import com.fileupload.domain.FileStatus;
import com.fileupload.dto.FileMetadataDto;
import com.fileupload.dto.PresignedUrlResponse;
import com.fileupload.service.FileService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Handles file metadata and management endpoints:
 * <ul>
 *   <li>GET    /api/files                           — list files (paginated)</li>
 *   <li>GET    /api/files/{id}                      — get file metadata</li>
 *   <li>DELETE /api/files/{id}                      — soft-delete a file</li>
 *   <li>GET    /api/files/{id}/presigned-url         — generate pre-signed S3 URL</li>
 *   <li>POST   /api/files/presigned-upload-url      — generate pre-signed S3 upload URL</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/files")
public class FileManagementController {

    private final FileService fileService;

    public FileManagementController(FileService fileService) {
        this.fileService = fileService;
    }

    /**
     * List files owned by a specific owner (paginated).
     *
     * <pre>
     * GET /api/files?ownerId=user123&page=0&size=20&sort=createdAt,desc
     * </pre>
     */
    @GetMapping
    public ResponseEntity<Page<FileMetadataDto>> listFiles(
        @RequestParam(value = "ownerId", required = false, defaultValue = "anonymous") String ownerId,
        @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {

        return ResponseEntity.ok(fileService.listFiles(ownerId, pageable));
    }

    /**
     * Get metadata for a specific file.
     *
     * <pre>
     * GET /api/files/{id}
     * </pre>
     */
    @GetMapping("/{id}")
    public ResponseEntity<FileMetadataDto> getFile(@PathVariable("id") String fileId) {
        return ResponseEntity.ok(fileService.getMetadata(fileId));
    }

    /**
     * Soft-delete a file (marks as DELETED; physical deletion happens asynchronously).
     *
     * <pre>
     * DELETE /api/files/{id}
     * </pre>
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFile(@PathVariable("id") String fileId) {
        fileService.deleteFile(fileId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Generate a pre-signed download URL for an S3-stored file.
     *
     * <pre>
     * GET /api/files/{id}/presigned-url?expiryMinutes=60
     * </pre>
     */
    @GetMapping("/{id}/presigned-url")
    public ResponseEntity<PresignedUrlResponse> generatePresignedDownloadUrl(
        @PathVariable("id") String fileId,
        @RequestParam(value = "expiryMinutes", defaultValue = "60") int expiryMinutes) {

        return ResponseEntity.ok(fileService.generatePresignedDownloadUrl(fileId, expiryMinutes));
    }

    /**
     * Generate a pre-signed S3 URL so the client can upload directly to S3.
     *
     * <pre>
     * POST /api/files/presigned-upload-url
     *   ?filename=photo.jpg&contentType=image/jpeg&expiryMinutes=15
     * </pre>
     */
    @PostMapping("/presigned-upload-url")
    public ResponseEntity<PresignedUrlResponse> generatePresignedUploadUrl(
        @RequestParam("filename")    String filename,
        @RequestParam("contentType") String contentType,
        @RequestParam(value = "expiryMinutes", defaultValue = "15") int expiryMinutes) {

        return ResponseEntity.ok(
            fileService.generatePresignedUploadUrl(filename, contentType, expiryMinutes));
    }

    /**
     * List files by status (admin / monitoring use).
     *
     * <pre>
     * GET /api/files/status/{status}?page=0&size=20
     * </pre>
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<Page<FileMetadataDto>> listByStatus(
        @PathVariable("status") FileStatus status,
        @PageableDefault(size = 20) Pageable pageable) {

        return ResponseEntity.ok(fileService.listFilesByStatus(status, pageable));
    }
}
