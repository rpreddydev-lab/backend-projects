package com.redis.masterclass.serialization;

import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * PrefixedStringRedisSerializer — Concept: Key Namespacing Serializer
 *
 * A lightweight {@link RedisSerializer} for String keys that automatically
 * prepends a fixed namespace prefix. This enforces consistent key naming
 * conventions at the serializer layer rather than in every service.
 *
 * Without this serializer, key namespacing must be done manually:
 *   redisTemplate.opsForValue().get("masterclass:product:" + id);  // everywhere
 *
 * With this serializer configured on the key serializer:
 *   template.setKeySerializer(new PrefixedStringRedisSerializer("masterclass:product:"));
 *   template.opsForValue().get(id);  // prefix added automatically
 *
 * Production naming convention:
 *   <app>:<environment>:<entity>:<identifier>
 *   e.g. masterclass:prod:product:PROD-001
 *        masterclass:prod:cart:user-42
 *        masterclass:prod:session:abc123
 *
 * Key design principles:
 *  1. Use ":" as namespace separator (Redis convention, works with redis-cli --scan)
 *  2. Avoid spaces and special characters in key names
 *  3. Keep keys short — each character costs memory (Redis key overhead ≈ 60 bytes + len)
 *  4. Always use a namespace prefix to isolate apps in shared Redis instances
 *  5. Use hashes ({tag}) for cluster slot affinity when related keys need co-location
 *
 * Charset:
 *  Redis is binary-safe but convention is UTF-8 for string keys.
 *  Using a different charset can cause redis-cli display issues.
 */
public class PrefixedStringRedisSerializer implements RedisSerializer<String> {

    private final String prefix;
    private final Charset charset;

    public PrefixedStringRedisSerializer(String prefix) {
        this(prefix, StandardCharsets.UTF_8);
    }

    public PrefixedStringRedisSerializer(String prefix, Charset charset) {
        this.prefix = (prefix != null) ? prefix : "";
        this.charset = charset;
    }

    /**
     * Serialize: prepend prefix and encode as UTF-8 bytes.
     * Redis key = prefix + value.
     */
    @Override
    public byte[] serialize(String value) throws SerializationException {
        if (value == null) {
            return null;
        }
        return (prefix + value).getBytes(charset);
    }

    /**
     * Deserialize: decode bytes and strip the prefix.
     * If the stored key does not start with the prefix (e.g. keys written
     * without this serializer), the raw string is returned as-is — allowing
     * interoperability with existing data.
     */
    @Override
    public String deserialize(byte[] bytes) throws SerializationException {
        if (bytes == null) {
            return null;
        }
        String raw = new String(bytes, charset);
        // Strip the prefix when reading back
        return raw.startsWith(prefix) ? raw.substring(prefix.length()) : raw;
    }

    public String getPrefix() {
        return prefix;
    }
}
