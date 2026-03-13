package com.cloud.masterclass.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.QueueDoesNotExistException;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.CreateTopicRequest;

import java.util.Map;

/**
 * LocalStack Initializer — creates AWS resources at startup for docker/test profiles.
 *
 * <p>In production (AWS profile), resources are created by Terraform before deployment.
 * In local/docker/test, LocalStack starts with no resources, so we create them here.
 *
 * <p>This class only activates on profiles that are NOT "aws" (i.e., local and docker).
 */
@Configuration
@Profile("!aws")   // Only runs when NOT the real AWS profile
public class LocalStackInitializer {

    private static final Logger log = LoggerFactory.getLogger(LocalStackInitializer.class);

    private final S3Client s3Client;
    private final SqsClient sqsClient;
    private final SnsClient snsClient;

    @Value("${aws.s3.bucket-name:cloud-masterclass-orders}")
    private String s3BucketName;

    @Value("${aws.sqs.order-queue-name:order-processing-queue}")
    private String orderQueueName;

    @Value("${aws.sqs.notification-queue-name:notification-queue}")
    private String notificationQueueName;

    @Value("${aws.sns.order-events-topic-name:order-events}")
    private String orderEventsTopicName;

    @Value("${aws.sns.alerts-topic-name:operational-alerts}")
    private String alertsTopicName;

    public LocalStackInitializer(S3Client s3Client, SqsClient sqsClient, SnsClient snsClient) {
        this.s3Client = s3Client;
        this.sqsClient = sqsClient;
        this.snsClient = snsClient;
    }

    /**
     * Create all LocalStack resources on application startup.
     * This mirrors what Terraform creates in real AWS.
     */
    @PostConstruct
    public void initializeLocalStackResources() {
        log.info("Initializing LocalStack resources (S3, SQS, SNS)...");
        createS3BucketIfNotExists();
        createSqsQueueIfNotExists(orderQueueName);
        createSqsQueueIfNotExists(notificationQueueName);
        createSnsTopicIfNotExists(orderEventsTopicName);
        createSnsTopicIfNotExists(alertsTopicName);
        log.info("LocalStack resources initialized successfully");
    }

    private void createS3BucketIfNotExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(s3BucketName).build());
            log.info("S3 bucket already exists: {}", s3BucketName);
        } catch (NoSuchBucketException e) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(s3BucketName).build());
            log.info("Created S3 bucket: {}", s3BucketName);
        } catch (Exception e) {
            log.warn("Could not check/create S3 bucket '{}': {}", s3BucketName, e.getMessage());
        }
    }

    private void createSqsQueueIfNotExists(String queueName) {
        try {
            sqsClient.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build());
            log.info("SQS queue already exists: {}", queueName);
        } catch (QueueDoesNotExistException e) {
            sqsClient.createQueue(CreateQueueRequest.builder()
                    .queueName(queueName)
                    .attributes(Map.of(
                            software.amazon.awssdk.services.sqs.model.QueueAttributeName.VISIBILITY_TIMEOUT, "30",
                            software.amazon.awssdk.services.sqs.model.QueueAttributeName.MESSAGE_RETENTION_PERIOD, "604800"
                    ))
                    .build());
            log.info("Created SQS queue: {}", queueName);
        } catch (Exception e) {
            log.warn("Could not check/create SQS queue '{}': {}", queueName, e.getMessage());
        }
    }

    private void createSnsTopicIfNotExists(String topicName) {
        try {
            snsClient.createTopic(CreateTopicRequest.builder().name(topicName).build());
            log.info("Ensured SNS topic exists: {}", topicName);
        } catch (Exception e) {
            log.warn("Could not create SNS topic '{}': {}", topicName, e.getMessage());
        }
    }
}
