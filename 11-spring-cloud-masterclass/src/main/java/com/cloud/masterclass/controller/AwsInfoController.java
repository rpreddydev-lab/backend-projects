package com.cloud.masterclass.controller;

import com.cloud.masterclass.messaging.SqsMessageProducer;
import com.cloud.masterclass.storage.S3StorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AWS Info Controller — runtime information about connected AWS services.
 *
 * <p>Useful for debugging in different environments (local, docker, AWS EKS).
 * Demonstrates reading configuration from environment variables / properties.
 */
@RestController
@RequestMapping("/api/v1/aws")
public class AwsInfoController {

    private final S3StorageService s3StorageService;
    private final SqsMessageProducer sqsProducer;

    @Value("${aws.region:us-east-1}")
    private String awsRegion;

    @Value("${aws.s3.bucket-name:cloud-masterclass-orders}")
    private String s3BucketName;

    @Value("${aws.sqs.order-queue-url:http://localhost:4566/000000000000/order-processing-queue}")
    private String sqsQueueUrl;

    @Value("${aws.sns.order-events-topic-arn:arn:aws:sns:us-east-1:000000000000:order-events}")
    private String snsTopicArn;

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String kafkaBootstrapServers;

    @Value("${spring.profiles.active:default}")
    private String activeProfile;

    public AwsInfoController(S3StorageService s3StorageService, SqsMessageProducer sqsProducer) {
        this.s3StorageService = s3StorageService;
        this.sqsProducer = sqsProducer;
    }

    /**
     * GET /api/v1/aws/info
     * Returns current AWS configuration details for the active environment.
     */
    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> getAwsInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("timestamp", Instant.now());
        info.put("profile", activeProfile);
        info.put("region", awsRegion);

        Map<String, Object> services = new LinkedHashMap<>();

        Map<String, String> s3 = new LinkedHashMap<>();
        s3.put("bucket", s3BucketName);
        s3.put("endpoint", activeProfile.contains("aws") ? "https://s3." + awsRegion + ".amazonaws.com" : "http://localhost:4566");
        services.put("s3", s3);

        Map<String, String> sqs = new LinkedHashMap<>();
        sqs.put("orderQueueUrl", sqsQueueUrl);
        sqs.put("approximateDepth", String.valueOf(getQueueDepthSafe()));
        services.put("sqs", sqs);

        Map<String, String> sns = new LinkedHashMap<>();
        sns.put("orderEventsTopicArn", snsTopicArn);
        services.put("sns", sns);

        Map<String, String> kafka = new LinkedHashMap<>();
        kafka.put("bootstrapServers", kafkaBootstrapServers);
        kafka.put("note", activeProfile.contains("aws") ? "AWS MSK" : "Local Kafka via Docker");
        services.put("kafka_msk", kafka);

        info.put("services", services);
        return ResponseEntity.ok(info);
    }

    private int getQueueDepthSafe() {
        try {
            return sqsProducer.getOrderQueueDepth();
        } catch (Exception e) {
            return -1; // SQS not available (e.g. default profile without LocalStack)
        }
    }
}
