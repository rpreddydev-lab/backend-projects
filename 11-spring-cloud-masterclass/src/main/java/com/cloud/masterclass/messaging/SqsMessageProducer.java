package com.cloud.masterclass.messaging;

import com.cloud.masterclass.event.OrderEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.util.List;
import java.util.Map;

/**
 * SQS Producer — sends order events as JSON messages to AWS SQS.
 *
 * <p><strong>AWS SQS concepts demonstrated:</strong>
 * <ul>
 *   <li>Standard queue vs FIFO queue</li>
 *   <li>Message attributes (metadata like event type)</li>
 *   <li>Message deduplication (for FIFO queues)</li>
 *   <li>Visibility timeout — message hidden from other consumers during processing</li>
 *   <li>Dead-Letter Queue (DLQ) — configured in Terraform, not in code</li>
 *   <li>Batch send — send up to 10 messages in a single API call</li>
 * </ul>
 *
 * <p><strong>SQS vs Kafka (MSK):</strong>
 * <ul>
 *   <li>SQS: managed, no infrastructure, good for fire-and-forget, max 14 day retention</li>
 *   <li>Kafka: ordered, replayable, long retention, better for event sourcing</li>
 *   <li>Pattern: use SQS for simple task queuing; Kafka for event streaming</li>
 * </ul>
 */
@Service
public class SqsMessageProducer {

    private static final Logger log = LoggerFactory.getLogger(SqsMessageProducer.class);

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final Counter sqsSentCounter;
    private final Counter sqsFailedCounter;

    @Value("${aws.sqs.order-queue-url:http://localhost:4566/000000000000/order-processing-queue}")
    private String orderQueueUrl;

    @Value("${aws.sqs.notification-queue-url:http://localhost:4566/000000000000/notification-queue}")
    private String notificationQueueUrl;

    public SqsMessageProducer(SqsClient sqsClient, ObjectMapper objectMapper, MeterRegistry meterRegistry) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.sqsSentCounter = Counter.builder("sqs.messages.sent")
                .description("Number of messages sent to SQS")
                .register(meterRegistry);
        this.sqsFailedCounter = Counter.builder("sqs.messages.failed")
                .description("Number of SQS send failures")
                .register(meterRegistry);
    }

    // ---------------------------------------------------------------
    // Send single message
    // ---------------------------------------------------------------

    /**
     * Send an order event to the order-processing queue.
     *
     * <p>Message attributes are key-value pairs that can be used by consumers
     * to filter messages without deserialising the body.
     * Example: only consume messages where {@code eventType = ORDER_CREATED}.
     *
     * @param event the order event to send
     * @return SQS message ID
     */
    public String sendOrderEvent(OrderEvent event) {
        try {
            String messageBody = objectMapper.writeValueAsString(event);

            SendMessageRequest request = SendMessageRequest.builder()
                    .queueUrl(orderQueueUrl)
                    .messageBody(messageBody)
                    // Message attributes — consumers can filter on these
                    .messageAttributes(Map.of(
                            "eventType", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getEventType())
                                    .build(),
                            "orderReference", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getOrderReference())
                                    .build(),
                            "customerId", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(event.getCustomerId())
                                    .build()
                    ))
                    // Delay delivery by 0 seconds (can be up to 900s = 15 min)
                    .delaySeconds(0)
                    .build();

            SendMessageResponse response = sqsClient.sendMessage(request);
            String messageId = response.messageId();
            log.info("Sent order event to SQS: orderRef={} eventType={} messageId={}",
                    event.getOrderReference(), event.getEventType(), messageId);
            sqsSentCounter.increment();
            return messageId;

        } catch (JsonProcessingException e) {
            sqsFailedCounter.increment();
            throw new RuntimeException("Failed to serialise order event for SQS", e);
        } catch (SqsException e) {
            sqsFailedCounter.increment();
            log.error("SQS send failed for orderRef={}: {}", event.getOrderReference(), e.getMessage());
            throw new RuntimeException("Failed to send message to SQS", e);
        }
    }

    /**
     * Send a notification message (e.g. email alert) to the notification queue.
     */
    public String sendNotification(String subject, String body) {
        try {
            SendMessageRequest request = SendMessageRequest.builder()
                    .queueUrl(notificationQueueUrl)
                    .messageBody(body)
                    .messageAttributes(Map.of(
                            "subject", MessageAttributeValue.builder()
                                    .dataType("String")
                                    .stringValue(subject)
                                    .build()
                    ))
                    .build();

            SendMessageResponse response = sqsClient.sendMessage(request);
            log.info("Sent notification to SQS: subject='{}' messageId={}", subject, response.messageId());
            sqsSentCounter.increment();
            return response.messageId();

        } catch (Exception e) {
            sqsFailedCounter.increment();
            log.error("Failed to send notification to SQS: {}", e.getMessage());
            throw new RuntimeException("Failed to send notification to SQS", e);
        }
    }

    // ---------------------------------------------------------------
    // Batch send — up to 10 messages per API call (cost-efficient)
    // ---------------------------------------------------------------

    /**
     * Send up to 10 order events in a single API call.
     * BatchSend costs 1 request unit instead of N units — use for bulk operations.
     */
    public void sendOrderEventsBatch(List<OrderEvent> events) {
        if (events.isEmpty()) return;
        if (events.size() > 10) {
            throw new IllegalArgumentException("SQS batch size limit is 10 messages");
        }

        List<SendMessageBatchRequestEntry> entries = new java.util.ArrayList<>();
        for (int i = 0; i < events.size(); i++) {
            OrderEvent event = events.get(i);
            try {
                entries.add(SendMessageBatchRequestEntry.builder()
                        .id(String.valueOf(i))  // unique ID within this batch
                        .messageBody(objectMapper.writeValueAsString(event))
                        .messageAttributes(Map.of(
                                "eventType", MessageAttributeValue.builder()
                                        .dataType("String")
                                        .stringValue(event.getEventType())
                                        .build()
                        ))
                        .build());
            } catch (JsonProcessingException e) {
                log.error("Failed to serialise event {} for batch SQS send", event.getOrderReference(), e);
            }
        }

        SendMessageBatchResponse response = sqsClient.sendMessageBatch(
                SendMessageBatchRequest.builder()
                        .queueUrl(orderQueueUrl)
                        .entries(entries)
                        .build());

        // Log successes
        response.successful().forEach(r ->
                log.info("Batch SQS sent: batchId={} messageId={}", r.id(), r.messageId()));

        // Log failures — do NOT silently discard failed batch entries
        if (!response.failed().isEmpty()) {
            response.failed().forEach(f ->
                    log.error("Batch SQS FAILED: batchId={} code={} msg={}", f.id(), f.code(), f.message()));
            sqsFailedCounter.increment(response.failed().size());
        }

        sqsSentCounter.increment(response.successful().size());
    }

    /**
     * Get the approximate number of messages in the order queue.
     * Useful for monitoring backlog via CloudWatch.
     */
    public int getOrderQueueDepth() {
        GetQueueAttributesResponse attrs = sqsClient.getQueueAttributes(
                GetQueueAttributesRequest.builder()
                        .queueUrl(orderQueueUrl)
                        .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE)
                        .build());

        int visible = Integer.parseInt(
                attrs.attributes().getOrDefault(
                        QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "0"));
        int inFlight = Integer.parseInt(
                attrs.attributes().getOrDefault(
                        QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE, "0"));

        log.debug("Order queue depth: visible={} inFlight={}", visible, inFlight);
        return visible + inFlight;
    }
}
