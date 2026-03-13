package com.cloud.masterclass.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsClient;

import java.net.URI;

/**
 * AWS SDK v2 Client Configuration.
 *
 * <p>Two profiles:
 * <ul>
 *   <li><strong>{@code !aws}</strong> — LocalStack clients pointing to localhost:4566
 *       (used in Docker Compose and integration tests via Testcontainers)</li>
 *   <li><strong>{@code aws}</strong> — Real AWS clients using the DefaultCredentialsProvider
 *       (IAM role on EKS via IRSA, or ~/.aws/credentials locally)</li>
 * </ul>
 *
 * <p><strong>AWS Credentials Chain (DefaultCredentialsProvider) in order:</strong>
 * <ol>
 *   <li>Environment variables: {@code AWS_ACCESS_KEY_ID}, {@code AWS_SECRET_ACCESS_KEY}</li>
 *   <li>Java system properties: {@code aws.accessKeyId}, {@code aws.secretAccessKey}</li>
 *   <li>AWS CLI profile: {@code ~/.aws/credentials}</li>
 *   <li>ECS task role credential endpoint</li>
 *   <li>EKS IRSA (IAM Roles for Service Accounts) — used in production EKS</li>
 *   <li>EC2 instance metadata service (IMDS)</li>
 * </ol>
 *
 * <p><strong>LocalStack</strong> simulates: S3, SQS, SNS, and more.
 * Run with {@code docker-compose up localstack}.
 */
@Configuration
public class AwsConfig {

    @Value("${aws.region:us-east-1}")
    private String awsRegion;

    // ---------------------------------------------------------------
    // LocalStack clients — for docker / test profiles
    // ---------------------------------------------------------------

    /**
     * S3 client pointing to LocalStack.
     * LocalStack runs on port 4566 and exposes the S3 API at /s3.
     */
    @Bean
    @Profile("!aws")   // all profiles EXCEPT "aws" use LocalStack
    public S3Client localS3Client(
            @Value("${localstack.endpoint:http://localhost:4566}") String endpoint,
            @Value("${localstack.access-key:test}") String accessKey,
            @Value("${localstack.secret-key:test}") String secretKey) {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(awsRegion))
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true) // required for LocalStack S3
                .build();
    }

    @Bean
    @Profile("!aws")
    public S3Presigner localS3Presigner(
            @Value("${localstack.endpoint:http://localhost:4566}") String endpoint,
            @Value("${localstack.access-key:test}") String accessKey,
            @Value("${localstack.secret-key:test}") String secretKey) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(awsRegion))
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }

    @Bean
    @Profile("!aws")
    public SqsClient localSqsClient(
            @Value("${localstack.endpoint:http://localhost:4566}") String endpoint,
            @Value("${localstack.access-key:test}") String accessKey,
            @Value("${localstack.secret-key:test}") String secretKey) {
        return SqsClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(awsRegion))
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }

    @Bean
    @Profile("!aws")
    public SnsClient localSnsClient(
            @Value("${localstack.endpoint:http://localhost:4566}") String endpoint,
            @Value("${localstack.access-key:test}") String accessKey,
            @Value("${localstack.secret-key:test}") String secretKey) {
        return SnsClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(awsRegion))
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }

    // ---------------------------------------------------------------
    // Real AWS clients — for "aws" profile (EKS production)
    // ---------------------------------------------------------------

    /**
     * Real S3 client using DefaultCredentialsProvider.
     * On EKS with IRSA, this automatically picks up the pod's IAM role.
     */
    @Bean
    @Profile("aws")
    public S3Client awsS3Client() {
        return S3Client.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }

    @Bean
    @Profile("aws")
    public S3Presigner awsS3Presigner() {
        return S3Presigner.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }

    @Bean
    @Profile("aws")
    public SqsClient awsSqsClient() {
        return SqsClient.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }

    @Bean
    @Profile("aws")
    public SnsClient awsSnsClient() {
        return SnsClient.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }
}
