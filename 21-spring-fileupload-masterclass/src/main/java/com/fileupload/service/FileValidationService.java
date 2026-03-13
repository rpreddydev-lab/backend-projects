package com.fileupload.service;

import com.fileupload.config.StorageProperties;
import com.fileupload.exception.FileValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates uploaded files: content-type, file extension, size, and magic bytes.
 */
@Service
public class FileValidationService {

    private static final Logger log = LoggerFactory.getLogger(FileValidationService.class);

    /** Magic-byte signatures: content-type → list of valid byte prefixes. */
    private static final Map<String, List<byte[]>> MAGIC_BYTES = Map.ofEntries(
        Map.entry("image/jpeg",      List.of(new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF})),
        Map.entry("image/png",       List.of(new byte[]{(byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})),
        Map.entry("image/gif",       List.of(new byte[]{0x47, 0x49, 0x46, 0x38, 0x37, 0x61},
                                              new byte[]{0x47, 0x49, 0x46, 0x38, 0x39, 0x61})),
        Map.entry("image/webp",      List.of(new byte[]{0x52, 0x49, 0x46, 0x46})),
        Map.entry("application/pdf", List.of(new byte[]{0x25, 0x50, 0x44, 0x46})),
        Map.entry("application/zip", List.of(new byte[]{0x50, 0x4B, 0x03, 0x04},
                                              new byte[]{0x50, 0x4B, 0x05, 0x06})),
        Map.entry("application/gzip",List.of(new byte[]{0x1F, (byte)0x8B})),
        Map.entry("video/mp4",       List.of(new byte[]{0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70},
                                              new byte[]{0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70})),
        Map.entry("audio/mpeg",      List.of(new byte[]{(byte)0xFF, (byte)0xFB},
                                              new byte[]{0x49, 0x44, 0x33}))
    );

    private static final Map<String, Set<String>> CONTENT_TYPE_EXTENSIONS = Map.ofEntries(
        Map.entry("image/jpeg",             Set.of("jpg", "jpeg")),
        Map.entry("image/png",              Set.of("png")),
        Map.entry("image/gif",              Set.of("gif")),
        Map.entry("image/webp",             Set.of("webp")),
        Map.entry("application/pdf",        Set.of("pdf")),
        Map.entry("application/zip",        Set.of("zip")),
        Map.entry("application/gzip",       Set.of("gz", "gzip")),
        Map.entry("text/plain",             Set.of("txt", "log", "csv")),
        Map.entry("text/csv",               Set.of("csv")),
        Map.entry("application/json",       Set.of("json")),
        Map.entry("application/xml",        Set.of("xml")),
        Map.entry("video/mp4",              Set.of("mp4")),
        Map.entry("audio/mpeg",             Set.of("mp3"))
    );

    private final StorageProperties properties;

    public FileValidationService(StorageProperties properties) {
        this.properties = properties;
    }

    /**
     * Full validation pipeline: size → content-type → extension → magic bytes.
     */
    public void validate(MultipartFile file) {
        validateNotEmpty(file);
        validateFileSize(file.getSize());
        String contentType = resolveContentType(file);
        validateContentType(contentType);
        validateExtension(file.getOriginalFilename(), contentType);
        validateMagicBytes(file, contentType);
    }

    /**
     * Validates just the size (used for chunk uploads where MultipartFile isn't available).
     */
    public void validateFileSize(long sizeBytes) {
        long max = properties.getUpload().getMaxFileSizeBytes();
        if (max > 0 && sizeBytes > max) {
            throw new FileValidationException(
                "File size %d bytes exceeds maximum allowed %d bytes".formatted(sizeBytes, max));
        }
    }

    /**
     * Sanitizes a filename: strips path separators and null bytes; trims whitespace.
     */
    public String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "upload";
        }
        return filename
            .replaceAll("[/\\\\]", "_")   // no path separators
            .replaceAll("[\u0000]", "")   // no null bytes
            .replaceAll("\\.{2,}", ".")   // no dot-dot sequences
            .trim();
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private void validateNotEmpty(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FileValidationException("File must not be empty");
        }
    }

    private String resolveContentType(MultipartFile file) {
        String ct = file.getContentType();
        return (ct == null || ct.isBlank()) ? "application/octet-stream" : ct.toLowerCase();
    }

    private void validateContentType(String contentType) {
        List<String> allowed = properties.getUpload().getAllowedContentTypes();
        if (allowed == null || allowed.isEmpty()) return;
        // Strip parameters (e.g. "text/plain; charset=utf-8")
        String baseType = contentType.split(";")[0].trim();
        boolean ok = allowed.stream().anyMatch(a ->
            a.equals("*/*") || a.equalsIgnoreCase(baseType) ||
            (a.endsWith("/*") && baseType.startsWith(a.substring(0, a.length() - 1))));
        if (!ok) {
            throw new FileValidationException(
                "Content type '%s' is not allowed. Allowed types: %s".formatted(baseType, allowed));
        }
    }

    private void validateExtension(String filename, String contentType) {
        List<String> allowedExts = properties.getUpload().getAllowedExtensions();
        if (allowedExts == null || allowedExts.isEmpty()) return;
        if (filename == null || !filename.contains(".")) {
            throw new FileValidationException("File must have an extension");
        }
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        if (!allowedExts.contains(ext)) {
            throw new FileValidationException(
                "File extension '.%s' is not allowed. Allowed: %s".formatted(ext, allowedExts));
        }
        // Cross-check extension against content-type
        Set<String> expectedExts = CONTENT_TYPE_EXTENSIONS.get(contentType.split(";")[0].trim());
        if (expectedExts != null && !expectedExts.contains(ext)) {
            log.warn("Extension '{}' does not match content type '{}' — possible spoofing", ext, contentType);
            throw new FileValidationException(
                "File extension '.%s' does not match content type '%s'".formatted(ext, contentType));
        }
    }

    private void validateMagicBytes(MultipartFile file, String contentType) {
        String baseType = contentType.split(";")[0].trim();
        List<byte[]> signatures = MAGIC_BYTES.get(baseType);
        if (signatures == null) return; // no known signature → skip

        byte[] header = new byte[8];
        int read;
        try (InputStream is = file.getInputStream()) {
            read = is.read(header);
        } catch (IOException e) {
            throw new FileValidationException("Cannot read file content for validation: " + e.getMessage());
        }
        if (read < 4) {
            throw new FileValidationException("File too small to validate magic bytes");
        }
        byte[] actualHeader = Arrays.copyOf(header, read);
        boolean matches = signatures.stream().anyMatch(sig -> startsWith(actualHeader, sig));
        if (!matches) {
            throw new FileValidationException(
                "File content does not match declared content type '%s' (magic bytes mismatch)".formatted(baseType));
        }
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) return false;
        }
        return true;
    }
}
