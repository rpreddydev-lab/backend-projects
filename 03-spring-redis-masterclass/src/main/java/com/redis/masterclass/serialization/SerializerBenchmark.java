package com.redis.masterclass.serialization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redis.masterclass.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.stereotype.Component;

/**
 * SerializerBenchmark — Concept: Redis Serialization Strategy Comparison
 *
 * Demonstrates the trade-offs between the four main Redis serialization
 * strategies available in Spring Data Redis. Run this in a test or at
 * startup to measure sizes and latencies for your own data shapes.
 *
 * ┌──────────────────────────────┬─────────┬──────────┬───────────────────────────┐
 * │ Serializer                   │ Size    │ Speed    │ Notes                     │
 * ├──────────────────────────────┼─────────┼──────────┼───────────────────────────┤
 * │ JdkSerializationRedisSerial. │ Largest │ Moderate │ Opaque binary, JVM-only   │
 * │ StringRedisSerializer        │ Minimal │ Fastest  │ Strings only, no types    │
 * │ GenericJackson2JsonRedis...  │ Medium  │ Fast     │ Includes @class metadata  │
 * │ CompressedJsonRedisSerial.   │ Smallest│ Slower   │ CPU cost for large values │
 * └──────────────────────────────┴─────────┴──────────┴───────────────────────────┘
 *
 * JDK Serialization — NEVER use in production:
 *  - Embeds full class descriptor in binary → huge payloads
 *  - Incompatible across JVM versions and class renames
 *  - Opaque: cannot inspect values in redis-cli
 *  - Vulnerable to deserialization attacks if not properly filtered
 *
 * StringRedisSerializer — for plain string values:
 *  - Zero overhead: the value IS the string
 *  - No type metadata → you own deserialization
 *  - Ideal for counters, flags, tokens, rate-limit slots
 *
 * GenericJackson2JsonRedisSerializer — best general-purpose choice:
 *  - Human-readable JSON, inspectable in redis-cli
 *  - Embeds "@class" for polymorphic deserialization
 *  - Slightly larger than plain JSON due to @class field
 *
 * CompressedJsonRedisSerializer — for large objects:
 *  - 3–10× smaller for text-heavy objects > 1 KB
 *  - Not human-readable in redis-cli (binary GZIP)
 *  - CPU cost: ~10–50 µs per compress/decompress (negligible vs network RTT)
 */
@Component
public class SerializerBenchmark {

    private static final Logger log = LoggerFactory.getLogger(SerializerBenchmark.class);

    private final ObjectMapper objectMapper;

    public SerializerBenchmark(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Measure and log serialized size for each strategy.
     * Returns a summary record with byte sizes for comparison.
     */
    public SerializerSizes measureSizes(Product product) {

        // 1. JDK Serialization
        @SuppressWarnings("deprecation")
        RedisSerializer<Object> jdkSerializer = new JdkSerializationRedisSerializer();
        int jdkBytes = serialize(jdkSerializer, product, "JDK");

        // 2. JSON (plain, no type metadata)
        int jsonBytes;
        try {
            byte[] raw = objectMapper.writeValueAsBytes(product);
            jsonBytes = raw.length;
            log.info("[SERIALIZER] Plain JSON:               {} bytes", jsonBytes);
        } catch (Exception e) {
            jsonBytes = -1;
        }

        // 3. GenericJackson2JsonRedisSerializer (with @class)
        GenericJackson2JsonRedisSerializer genericJson =
                new GenericJackson2JsonRedisSerializer(objectMapper);
        int genericJsonBytes = serialize(genericJson, product, "GenericJackson2Json");

        // 4. Compressed JSON (GZIP over JSON)
        CompressedJsonRedisSerializer<Product> compressed =
                new CompressedJsonRedisSerializer<>(objectMapper, Product.class);
        int compressedBytes = serialize(compressed, product, "CompressedJson");

        // 5. String (reference: just serialize the id)
        StringRedisSerializer strSerializer = new StringRedisSerializer();
        int strBytes = serialize(strSerializer, product.getId(), "StringKey");

        double ratio = compressedBytes > 0 && jsonBytes > 0
                ? (double) compressedBytes / jsonBytes : 1.0;
        log.info("[SERIALIZER] Compression ratio (Compressed/PlainJSON): {:.2f}", ratio);

        return new SerializerSizes(jdkBytes, jsonBytes, genericJsonBytes, compressedBytes, strBytes);
    }

    @SuppressWarnings("unchecked")
    private <T> int serialize(RedisSerializer<T> serializer, T value, String label) {
        try {
            byte[] bytes = serializer.serialize(value);
            int size = (bytes != null) ? bytes.length : 0;
            log.info("[SERIALIZER] {:30s} {} bytes", label + ":", size);
            return size;
        } catch (Exception e) {
            log.warn("[SERIALIZER] {} failed: {}", label, e.getMessage());
            return -1;
        }
    }

    /**
     * Immutable result record holding serialized sizes for each strategy.
     */
    public record SerializerSizes(
            int jdkBytes,
            int plainJsonBytes,
            int genericJsonBytes,
            int compressedBytes,
            int stringKeyBytes
    ) {
        /** Compression savings vs plain JSON, as percentage. */
        public double compressionSavingsPercent() {
            if (plainJsonBytes <= 0 || compressedBytes <= 0) return 0;
            return (1.0 - (double) compressedBytes / plainJsonBytes) * 100;
        }

        /** JDK serialization overhead vs plain JSON, as multiplier. */
        public double jdkOverheadMultiplier() {
            if (plainJsonBytes <= 0 || jdkBytes <= 0) return 1;
            return (double) jdkBytes / plainJsonBytes;
        }
    }
}
