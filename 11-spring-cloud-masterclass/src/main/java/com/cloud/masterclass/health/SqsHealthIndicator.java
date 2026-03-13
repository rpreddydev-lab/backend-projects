package com.cloud.masterclass.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

import java.util.Map;

/**
 * Custom health indicator for SQS connectivity.
 * Exposed at /actuator/health/sqs
 */
@Component("sqs")
public class SqsHealthIndicator implements HealthIndicator {

    private final SqsClient sqsClient;
    private final String queueUrl;

    public SqsHealthIndicator(SqsClient sqsClient,
            @org.springframework.beans.factory.annotation.Value(
                "${aws.sqs.order-queue-url:http://localhost:4566/000000000000/order-processing-queue}")
            String queueUrl) {
        this.sqsClient = sqsClient;
        this.queueUrl = queueUrl;
    }

    @Override
    public Health health() {
        try {
            Map<QueueAttributeName, String> attrs = sqsClient.getQueueAttributes(
                    GetQueueAttributesRequest.builder()
                            .queueUrl(queueUrl)
                            .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES)
                            .build()).attributes();

            int depth = Integer.parseInt(
                    attrs.getOrDefault(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "0"));

            return Health.up()
                    .withDetail("queueUrl", queueUrl)
                    .withDetail("approximateMessageCount", depth)
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("queueUrl", queueUrl)
                    .withException(e)
                    .build();
        }
    }
}
