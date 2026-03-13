package com.redis.masterclass.serialization;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * CompressedJsonRedisSerializer — Concept: Custom Redis Serializer + GZIP Compression
 *
 * Implements {@link RedisSerializer} to provide transparent GZIP compression
 * on top of standard JSON serialization. This is the production pattern for
 * storing large objects (e.g. product catalogs, user profiles with history)
 * in Redis where memory cost is a constraint.
 *
 * Serialization pipeline:
 *   Object → Jackson JSON bytes → GZIP compressed bytes → Redis
 *
 * Deserialization pipeline:
 *   Redis bytes → GZIP decompress → JSON bytes → Jackson Object
 *
 * When to use:
 *  ✓ Cached values are large (> 1 KB) — typical compression ratio 3–10×
 *  ✓ Redis memory is the bottleneck, not CPU
 *  ✓ Values are text-heavy (JSON, HTML, XML compress well)
 *
 * When NOT to use:
 *  ✗ Small values (< 200 bytes) — GZIP header overhead exceeds savings
 *  ✗ Already-compressed content (images, zipped files)
 *  ✗ CPU is the bottleneck (each read/write pays compress/decompress cost)
 *
 * Alternatives:
 *  - Snappy: faster compress/decompress, slightly lower ratio (Google's codec)
 *  - LZ4: best for speed-critical paths, decent ratio
 *  - Zstd: best ratio, adjustable compression level, requires native lib
 *
 * @param <T> the type to serialize / deserialize
 */
public class CompressedJsonRedisSerializer<T> implements RedisSerializer<T> {

    private static final byte[] GZIP_MAGIC = {0x1f, (byte) 0x8b};

    private final ObjectMapper objectMapper;
    private final Class<T> type;

    public CompressedJsonRedisSerializer(ObjectMapper objectMapper, Class<T> type) {
        this.objectMapper = objectMapper;
        this.type = type;
    }

    /**
     * Serialize: Object → JSON → GZIP bytes.
     * Returns null for null input (Redis convention — DELETE the key).
     */
    @Override
    public byte[] serialize(T value) throws SerializationException {
        if (value == null) {
            return null;
        }
        try {
            byte[] json = objectMapper.writeValueAsBytes(value);
            return gzip(json);
        } catch (IOException e) {
            throw new SerializationException("Failed to serialize and compress value", e);
        }
    }

    /**
     * Deserialize: Redis bytes → detect GZIP → decompress → JSON → Object.
     *
     * Graceful fallback: if bytes are NOT GZIP-compressed (e.g. written by
     * a previous non-compressed serializer), attempts plain JSON parsing.
     * This allows rolling deployments without cache invalidation.
     */
    @Override
    public T deserialize(byte[] bytes) throws SerializationException {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            byte[] json = isGzipped(bytes) ? gunzip(bytes) : bytes;
            return objectMapper.readValue(json, type);
        } catch (IOException e) {
            throw new SerializationException("Failed to decompress and deserialize value", e);
        }
    }

    // ── Compression helpers ───────────────────────────────────────────────────

    private byte[] gzip(byte[] data) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(data.length);
        try (GZIPOutputStream gzip = new GZIPOutputStream(bos)) {
            gzip.write(data);
        }
        return bos.toByteArray();
    }

    private byte[] gunzip(byte[] compressed) throws IOException {
        ByteArrayInputStream bis = new ByteArrayInputStream(compressed);
        try (GZIPInputStream gzip = new GZIPInputStream(bis);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = gzip.read(buffer)) != -1) {
                bos.write(buffer, 0, n);
            }
            return bos.toByteArray();
        }
    }

    /** Detect GZIP magic bytes (0x1f 0x8b) at start of byte array. */
    private boolean isGzipped(byte[] bytes) {
        return bytes.length >= 2
                && bytes[0] == GZIP_MAGIC[0]
                && bytes[1] == GZIP_MAGIC[1];
    }

    /**
     * Measure compression ratio for observability / tuning.
     * Returns (compressedSize / originalSize). Values < 1.0 indicate savings.
     */
    public double compressionRatio(T value) {
        try {
            byte[] raw = objectMapper.writeValueAsBytes(value);
            byte[] compressed = gzip(raw);
            return (double) compressed.length / raw.length;
        } catch (IOException e) {
            return 1.0;
        }
    }
}
