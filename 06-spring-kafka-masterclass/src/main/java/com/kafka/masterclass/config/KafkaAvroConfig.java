package com.kafka.masterclass.config;

import com.kafka.masterclass.interceptor.AuditProducerInterceptor;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Avro + Schema Registry Producer Config
 *
 * Concept: Schema Registry & Schema Evolution
 *
 *  - KafkaAvroSerializer serializes Avro GenericRecord / SpecificRecord to bytes.
 *  - Before first produce, it registers the schema with Schema Registry and gets
 *    a Schema ID (integer). The 5-byte prefix [0x00 | schema-id-4-bytes] is
 *    prepended to every message payload.
 *  - Consumer uses KafkaAvroDeserializer which reads the schema ID, fetches the
 *    writer schema from Schema Registry, and deserializes accordingly.
 *  - Schema Evolution rules:
 *      BACKWARD — new schema can read data written by old schema (add optional fields)
 *      FORWARD  — old schema can read data written by new schema
 *      FULL     — both backward and forward compatible
 *  - Adding a nullable field with a default satisfies BACKWARD compatibility.
 */
@Configuration
public class KafkaAvroConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${app.kafka.schema-registry-url}")
    private String schemaRegistryUrl;

    @Bean("avroProducerFactory")
    public ProducerFactory<String, Object> avroProducerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,    bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        props.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, schemaRegistryUrl);
        props.put(ProducerConfig.ACKS_CONFIG,                 "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG,   true);
        props.put(ProducerConfig.RETRIES_CONFIG,              3);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG,     "snappy");
        props.put(ProducerConfig.INTERCEPTOR_CLASSES_CONFIG,
                AuditProducerInterceptor.class.getName());
        // auto.register.schemas=true (default) — Schema Registry registers schema automatically
        // Set to false in production to enforce governance: schema must be pre-registered
        props.put("auto.register.schemas", true);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean("avroKafkaTemplate")
    public KafkaTemplate<String, Object> avroKafkaTemplate() {
        return new KafkaTemplate<>(avroProducerFactory());
    }
}
