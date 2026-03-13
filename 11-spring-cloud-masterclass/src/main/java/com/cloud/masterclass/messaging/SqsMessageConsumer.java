package com.cloud.masterclass.messaging;

import com.cloud.masterclass.event.OrderEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.util.List;

/**
 * SQS Consumer — polls the order-processing queue and processes messages.
 *
 * <p><strong>Polling vs Push:</strong> SQS uses a polling model. This class
 * uses Spring's {@code @Scheduled} to poll every 5 seconds (long polling enabled).
 * In production, consider AWS Lambda triggers on SQS for a serverless approach.
 *
 * <p><strong>Key concepts:</strong>
 * <ul>
 *   <li>Long polling ({@code WaitTimeSeconds=20}) — reduces empty responses and costs</li>
 *   <li>Visibility timeout — message is hidden for 30s during processing</li>
 *   <li>Explicit delete after success — if we crash mid-processing, the message reappears</li>
 *   <li>At-least-once delivery — idempotent processing is required</li>
 *   <li>DLQ handling — after maxReceiveCount failures, AWS moves to DLQ automatically</li>
 * </ul>
 */
@Service
public class SqsMessageConsumer {

    private static final Logger log = LoggerFactory.getLogger(SqsMessageConsumer.class);
    private static final int MAX_MESSAGES_PER_POLL = 10;   // SQS max per receive call
    private static final int WAIT_TIME_SECONDS = 20;        // Long polling

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final Counter sqsProcessedCounter;
    private final Counter sqsErrorCounter;

    @Value("${aws.sqs.order-queue-url:http://localhost:4566/000000000000/order-processing-queue}")
    private String orderQueueUrl;

    @Value("${aws.sqs.polling-enabled:true}")
    private boolean pollingEnabled;

    public SqsMessageConsumer(SqsClient sqsClient, ObjectMapper objectMapper, MeterRegistry meterRegistry) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.sqsProcessedCounter = Counter.builder("sqs.messages.processed")
                .description("Successfully processed SQS messages")
                .register(meterRegistry);
        this.sqsErrorCounter = Counter.builder("sqs.messages.errors")
                .description("SQS messages that failed processing")
                .register(meterRegistry);
    }

    // ---------------------------------------------------------------
    // Scheduled polling loop
    // ---------------------------------------------------------------

    /**
     * Poll the SQS queue every 5 seconds.
     * Long polling: waits up to 20 seconds for messages before returning empty.
     * This drastically reduces API calls and costs compared to short polling.
     *
     * <p>In production, you may prefer AWS Lambda triggered by SQS events instead.
     */
    @Scheduled(fixedDelayString = "${aws.sqs.poll-interval-ms:5000}")
    public void pollOrderQueue() {
        if (!pollingEnabled) return;

        ReceiveMessageRequest receiveRequest = ReceiveMessageRequest.builder()
                .queueUrl(orderQueueUrl)
                .maxNumberOfMessages(MAX_MESSAGES_PER_POLL)
                .waitTimeSeconds(WAIT_TIME_SECONDS)  // long polling
                // Also receive message attributes for filtering
                .messageAttributeNames("All")
                .attributeNames(QueueAttributeName.ALL)
                .build();

        List<Message> messages;
        try {
            messages = sqsClient.receiveMessage(receiveRequest).messages();
        } catch (SqsException e) {
            log.error("Failed to receive messages from SQS: {}", e.getMessage());
            return;
        }

        if (messages.isEmpty()) {
            return; // nothing to process
        }

        log.debug("Received {} messages from order queue", messages.size());

        for (Message message : messages) {
            processMessage(message);
        }
    }

    // ---------------------------------------------------------------
    // Message processing
    // ---------------------------------------------------------------

    /**
     * Process a single SQS message.
     * Pattern: process → delete on success, DON'T delete on failure (let DLQ handle it).
     */
    private void processMessage(Message message) {
        String receiptHandle = message.receiptHandle();
        log.info("Processing SQS message: id={} body={}", message.messageId(),
                message.body().substring(0, Math.min(100, message.body().length())));

        try {
            OrderEvent event = objectMapper.readValue(message.body(), OrderEvent.class);
            handleOrderEvent(event, message.messageId());

            // SUCCESS — delete from queue so it isn't re-processed
            deleteMessage(receiptHandle);
            sqsProcessedCounter.increment();

        } catch (Exception e) {
            sqsErrorCounter.increment();
            log.error("Failed to process SQS message id={}: {}. Message will become visible again after visibility timeout.",
                    message.messageId(), e.getMessage(), e);
            // DO NOT delete — message will become visible again after visibility timeout
            // After maxReceiveCount failures, SQS automatically moves it to the DLQ
        }
    }

    /**
     * Business logic for handling an order event received via SQS.
     * This is where you put your domain logic or delegate to a service.
     */
    private void handleOrderEvent(OrderEvent event, String sqsMessageId) {
        log.info("Handling SQS order event: type={} orderRef={}",
                event.getEventType(), event.getOrderReference());

        switch (event.getEventType()) {
            case OrderEvent.TYPE_ORDER_CREATED:
                log.info("New order received via SQS: {} for customer {}",
                        event.getOrderReference(), event.getCustomerId());
                // Trigger inventory check, warehouse notification, etc.
                break;

            case OrderEvent.TYPE_ORDER_STATUS_CHANGED:
                log.info("Order status changed via SQS: {} -> {} -> {}",
                        event.getOrderReference(), event.getPreviousStatus(), event.getStatus());
                // Trigger email notification, update CRM, etc.
                break;

            case OrderEvent.TYPE_INVOICE_UPLOADED:
                log.info("Invoice uploaded to S3 for order: {} key={}",
                        event.getOrderReference(), event.getInvoiceS3Key());
                // Send download link to customer
                break;

            default:
                log.warn("Unknown SQS event type: {}", event.getEventType());
        }
    }

    // ---------------------------------------------------------------
    // Delete message
    // ---------------------------------------------------------------

    /**
     * Delete a message from SQS after successful processing.
     * If this is not called, the message becomes visible again after the visibility timeout.
     */
    private void deleteMessage(String receiptHandle) {
        sqsClient.deleteMessage(DeleteMessageRequest.builder()
                .queueUrl(orderQueueUrl)
                .receiptHandle(receiptHandle)
                .build());
    }
}
