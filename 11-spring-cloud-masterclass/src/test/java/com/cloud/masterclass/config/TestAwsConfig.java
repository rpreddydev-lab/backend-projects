package com.cloud.masterclass.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsClient;

import static org.mockito.Mockito.mock;

/**
 * Test-only AWS configuration.
 *
 * <p>Provides mock AWS SDK clients so tests don't need a running LocalStack or real AWS.
 * The {@code @Primary} annotation ensures these beans override the profile-scoped
 * ones from {@link AwsConfig} when the test context loads.
 *
 * <p>Import this in tests that need the full Spring context but not real AWS:
 * <pre>
 *   {@code @Import(TestAwsConfig.class)}
 * </pre>
 */
@TestConfiguration
public class TestAwsConfig {

    @Bean
    @Primary
    public S3Client testS3Client() {
        return mock(S3Client.class);
    }

    @Bean
    @Primary
    public S3Presigner testS3Presigner() {
        return mock(S3Presigner.class);
    }

    @Bean
    @Primary
    public SqsClient testSqsClient() {
        return mock(SqsClient.class);
    }

    @Bean
    @Primary
    public SnsClient testSnsClient() {
        return mock(SnsClient.class);
    }
}
