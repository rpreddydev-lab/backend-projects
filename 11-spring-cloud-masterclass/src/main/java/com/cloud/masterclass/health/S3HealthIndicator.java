package com.cloud.masterclass.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketResponse;

/**
 * Custom health indicator for S3 bucket connectivity.
 * Exposed at /actuator/health/s3
 */
@Component("s3")
public class S3HealthIndicator implements HealthIndicator {

    private final S3Client s3Client;
    private final String bucketName;

    public S3HealthIndicator(S3Client s3Client,
            @org.springframework.beans.factory.annotation.Value(
                "${aws.s3.bucket-name:cloud-masterclass-orders}") String bucketName) {
        this.s3Client = s3Client;
        this.bucketName = bucketName;
    }

    @Override
    public Health health() {
        try {
            HeadBucketResponse response = s3Client.headBucket(
                    HeadBucketRequest.builder().bucket(bucketName).build());
            return Health.up()
                    .withDetail("bucket", bucketName)
                    .withDetail("region", response.bucketRegion())
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("bucket", bucketName)
                    .withException(e)
                    .build();
        }
    }
}
