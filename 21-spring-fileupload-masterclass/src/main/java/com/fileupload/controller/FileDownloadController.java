package com.fileupload.controller;

import com.fileupload.domain.FileMetadata;
import com.fileupload.service.FileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Handles file download endpoints:
 * <ul>
 *   <li>GET /api/files/{id}/content            — full download</li>
 *   <li>GET /api/files/{id}/content (Range:)   — partial content (HTTP 206)</li>
 *   <li>GET /api/files/zip?ids=id1,id2,…       — on-the-fly ZIP archive</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/files")
public class FileDownloadController {

    private static final Logger log = LoggerFactory.getLogger(FileDownloadController.class);

    private final FileService fileService;

    public FileDownloadController(FileService fileService) {
        this.fileService = fileService;
    }

    /**
     * Download a file — supports optional {@code Range} header for partial content.
     *
     * <pre>
     * GET /api/files/{id}/content
     * Range: bytes=0-1023          (optional)
     * </pre>
     *
     * Returns 200 for a full download, 206 for a ranged response.
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<InputStreamResource> downloadFile(
        @PathVariable("id") String fileId,
        @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader) {

        FileMetadata metadata = fileService.findAvailable(fileId);

        if (rangeHeader != null && !rangeHeader.isBlank()) {
            return handleRangeRequest(fileId, metadata, rangeHeader);
        }

        InputStream stream = fileService.downloadFile(fileId);
        HttpHeaders headers = buildDownloadHeaders(metadata, false);
        return ResponseEntity.ok()
            .headers(headers)
            .contentLength(metadata.getSizeBytes())
            .contentType(resolveMediaType(metadata.getContentType()))
            .body(new InputStreamResource(stream));
    }

    /**
     * Download multiple files as a single ZIP archive (streamed, no temp file).
     *
     * <pre>
     * GET /api/files/zip?ids=id1,id2,id3
     * </pre>
     */
    @GetMapping("/zip")
    public ResponseEntity<Void> downloadZip(
        @RequestParam("ids") List<String> fileIds,
        jakarta.servlet.http.HttpServletResponse response) throws IOException {

        response.setStatus(HttpStatus.OK.value());
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"files.zip\"");
        response.setHeader("X-Content-Type-Options", "nosniff");

        fileService.downloadZip(fileIds, response.getOutputStream());
        response.getOutputStream().flush();
        return ResponseEntity.ok().build();
    }

    // ── Range request handling ────────────────────────────────────────────────

    private ResponseEntity<InputStreamResource> handleRangeRequest(
        String fileId, FileMetadata metadata, String rangeHeader) {

        long fileSize = metadata.getSizeBytes();
        long[] range = parseRangeHeader(rangeHeader, fileSize);
        long rangeStart = range[0];
        long rangeEnd   = range[1];
        long contentLength = rangeEnd - rangeStart + 1;

        InputStream stream = fileService.downloadFileRange(fileId, rangeStart, rangeEnd);

        HttpHeaders headers = buildDownloadHeaders(metadata, true);
        headers.add(HttpHeaders.CONTENT_RANGE,
            "bytes %d-%d/%d".formatted(rangeStart, rangeEnd, fileSize));
        headers.add(HttpHeaders.ACCEPT_RANGES, "bytes");

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
            .headers(headers)
            .contentLength(contentLength)
            .contentType(resolveMediaType(metadata.getContentType()))
            .body(new InputStreamResource(stream));
    }

    /**
     * Parses {@code Range: bytes=start-end} into {@code [start, end]}.
     * Handles suffix ranges ({@code bytes=-500}) and open-ended ranges ({@code bytes=500-}).
     */
    private long[] parseRangeHeader(String rangeHeader, long fileSize) {
        try {
            String value = rangeHeader.trim().replaceFirst("^(?i)bytes=", "");
            String[] parts = value.split("-", 2);
            long start, end;
            if (parts[0].isBlank()) {
                // suffix range: bytes=-500  → last 500 bytes
                long suffix = Long.parseLong(parts[1].trim());
                start = Math.max(0, fileSize - suffix);
                end   = fileSize - 1;
            } else {
                start = Long.parseLong(parts[0].trim());
                end   = (parts[1].isBlank()) ? fileSize - 1 : Long.parseLong(parts[1].trim());
            }
            end = Math.min(end, fileSize - 1);
            if (start > end || start < 0) {
                throw new IllegalArgumentException("Invalid range");
            }
            return new long[]{start, end};
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                "Invalid Range header '" + rangeHeader + "': " + ex.getMessage());
        }
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private HttpHeaders buildDownloadHeaders(FileMetadata metadata, boolean inline) {
        HttpHeaders headers = new HttpHeaders();
        String disposition = inline ? "inline" : "attachment";
        headers.add(HttpHeaders.CONTENT_DISPOSITION,
            "%s; filename=\"%s\"".formatted(disposition, metadata.getOriginalFilename()));
        headers.add(HttpHeaders.ACCEPT_RANGES, "bytes");
        headers.add("X-Content-Type-Options", "nosniff");
        if (metadata.getChecksumSha256() != null) {
            headers.add("X-Checksum-SHA256", metadata.getChecksumSha256());
        }
        return headers;
    }

    private MediaType resolveMediaType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
