package com.kafka.masterclass.serialization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;

import java.util.Map;

/**
 * Custom JSON Serde — Concept: Custom Serializer/Deserializer
 *
 * Kafka Streams requires Serdes (Serializer + Deserializer) for both keys and values.
 * Spring Kafka provides JsonSerde out of the box, but this class shows how to
 * build your own for full control.
 *
 * Serde<T> = Serializer<T> + Deserializer<T>
 *
 * Use cases for custom Serdes:
 *  - Avro/Protobuf serialization
 *  - Encryption/decryption at the serde layer
 *  - Custom compression
 *  - Field redaction (PII filtering)
 *  - Schema validation
 *
 * This JsonSerde uses Jackson with JavaTimeModule for LocalDateTime support.
 */
public class JsonSerde<T> implements Serde<T> {

    private final Class<T>     targetType;
    private final ObjectMapper mapper;

    public JsonSerde(Class<T> targetType) {
        this.targetType = targetType;
        this.mapper = new ObjectMapper();
        this.mapper.registerModule(new JavaTimeModule());
        this.mapper.disable(
                com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Override
    public Serializer<T> serializer() {
        return new Serializer<>() {
            @Override
            public byte[] serialize(String topic, T data) {
                if (data == null) return null;
                try {
                    return mapper.writeValueAsBytes(data);
                } catch (Exception e) {
                    throw new SerializationException("Error serializing to JSON: " + e.getMessage(), e);
                }
            }

            @Override
            public void configure(Map<String, ?> configs, boolean isKey) {}

            @Override
            public void close() {}
        };
    }

    @Override
    public Deserializer<T> deserializer() {
        return new Deserializer<>() {
            @Override
            public T deserialize(String topic, byte[] data) {
                if (data == null || data.length == 0) return null;
                try {
                    return mapper.readValue(data, targetType);
                } catch (Exception e) {
                    throw new SerializationException(
                            "Error deserializing JSON to " + targetType.getSimpleName()
                                    + ": " + e.getMessage(), e);
                }
            }

            @Override
            public void configure(Map<String, ?> configs, boolean isKey) {}

            @Override
            public void close() {}
        };
    }

    @Override
    public void configure(Map<String, ?> configs, boolean isKey) {}

    @Override
    public void close() {}
}
