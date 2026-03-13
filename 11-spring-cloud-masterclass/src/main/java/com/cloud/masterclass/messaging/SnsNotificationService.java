package com.cloud.masterclass.messaging;

import com.cloud.masterclass.event.OrderEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.*;

import java.util.Map;

/**
 * SNS Notification Service — fan-out notifications via AWS SNS.
 *
 * <p><strong>AWS SNS concepts demonstrated:</strong>
 * <ul>
 *   <li>Topic creation and ARN management</li>
 *   <li>Publishing JSON messages with message attributes</li>
 *   <li>Message filtering — subscribers receive only relevant event types</li>
 *   <li>Fan-out pattern: one SNS topic, multiple SQS queue subscribers</li>
 *   <li>Dead Letter Queue on SNS subscriptions</li>
 * </ul>
 *
 * <p><strong>SNS Fan-out architecture:</strong>
 * <pre>
 *   Order Service
 *       │
 *       ▼
 *   SNS Topic (order-events)
 *       │
 *   ┌───┴────────────────────────────┐
 *   │                                │
 *   ▼                                ▼
 *   SQS Queue (email-notifications)  SQS Queue (inventory-updates)
 *       │                                │
 *   Lambda (send email)             Lambda (update stock)
 * </pre>
 *
 * <p>This allows multiple independent services to react to the same event
 * without any coupling between them.
 */
@Service
public class SnsNotificationService {

    private static final Logger log = LoggerFactory.getLogger(SnsNotificationService.class);

    private final SnsClient snsClient;
    private final ObjectMapper objectMapper;

    @Value("${aws.sns.order-events-topic-arn:arn:aws:sns:us-east-1:000000000000:order-events}")
    private String orderEventsTopicArn;

    @Value("${aws.sns.alerts-topic-arn:arn:aws:sns:us-east-1:000000000000:operational-alerts}")
    private String alertsTopicArn;

    public SnsNotificationService(SnsClient snsClient, ObjectMapper objectMapper) {
        this.snsClient = snsClient;
        this.objectMapper = objectMapper;
    }

    // ---------------------------------------------------------------
    // Order event notifications
    // ---------------------------------------------------------------

    /**
     * Publish an order event to the SNS topic.
     *
     * <p>Message attributes enable subscription filter policies.
     * Example: the email service subscribes with filter:
     * {@code {"eventType": ["ORDER_CREATED", "ORDER_STATUS_CHANGED"]}}
     *
     * @param event the order event to publish
     * @return SNS message ID
     */
    public String publishOrderEvent(OrderEvent event) {
        try {
            String messageBody = objectMapper.writeValueAsString(event);

            PublishRequest request = PublishRequest.builder()
                    .topicArn(orderEventsTopicArn)
                    .message(messageBody)
                    .subject("Order Event: " + event.getEventType())
                    // Message attributes — used for subscription filter policies
                    .messageAttributes(Map.of(
                            "eventType", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getEventType())
                                    .build(),
                            "orderStatus", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getStatus() != null ? event.getStatus().name() : "UNKNOWN")
                                    .build(),
                            "customerId", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getCustomerId())
                                    .build()
                    ))
                    .build();

            PublishResponse response = snsClient.publish(request);
            log.info("Published to SNS: eventType={} orderRef={} messageId={}",
                    event.getEventType(), event.getOrderReference(), response.messageId());
            return response.messageId();

        } catch (Exception e) {
            log.error("Failed to publish SNS event for order {}: {}", event.getOrderReference(), e.getMessage(), e);
            throw new RuntimeException("SNS publish failed", e);
        }
    }

    // ---------------------------------------------------------------
    // Operational alerts
    // ---------------------------------------------------------------

    /**
     * Send an operational alert (e.g. system degradation, stuck orders).
     * Subscribed by PagerDuty, Slack webhook, or email in production.
     */
    public String sendOperationalAlert(String alertType, String message) {
        log.warn("Sending operational alert: type={} message={}", alertType, message);

        PublishRequest request = PublishRequest.builder()
                .topicArn(alertsTopicArn)
                .subject("[ALERT] " + alertType)
                .message(message)
                .messageAttributes(Map.of(
                        "alertType", MessageAttributeValue.builder()
                                .dataType("String")
                                .stringValue(alertType)
                                .build()
                ))
                .build();

        PublishResponse response = snsClient.publish(request);
        log.info("Operational alert sent to SNS: messageId={}", response.messageId());
        return response.messageId();
    }

    // ---------------------------------------------------------------
    // Topic management (used by StorageInitializer at startup)
    // ---------------------------------------------------------------

    /**
     * Create an SNS topic if it doesn't already exist.
     * CreateTopic is idempotent — calling it multiple times is safe.
     *
     * @return topic ARN
     */
    public String createTopicIfNotExists(String topicName) {
        CreateTopicResponse response = snsClient.createTopic(
                CreateTopicRequest.builder().name(topicName).build());
        String arn = response.topicArn();
        log.info("SNS topic ensured: name={} arn={}", topicName, arn);
        return arn;
    }

    /**
     * Subscribe an SQS queue to an SNS topic.
     * After this, every SNS publish will deliver a copy to that SQS queue.
     *
     * @param topicArn SNS topic ARN
     * @param sqsQueueArn SQS queue ARN (NOT URL)
     * @return subscription ARN
     */
    public String subscribeQueue(String topicArn, String sqsQueueArn) {
        SubscribeResponse response = snsClient.subscribe(SubscribeRequest.builder()
                .topicArn(topicArn)
                .protocol("sqs")
                .endpoint(sqsQueueArn)
                .build());
        log.info("Subscribed SQS {} to SNS topic {}: subscriptionArn={}",
                sqsQueueArn, topicArn, response.subscriptionArn());
        return response.subscriptionArn();
    }
}
