package com.kafka.masterclass.consumer;

import com.kafka.masterclass.model.PaymentEvent;
import com.kafka.masterclass.model.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Payment Consumer — demonstrates an INDEPENDENT consumer group on the
 * payments topic. Multiple consumer groups each receive ALL messages.
 *
 * This is the pub-sub model: one group might process payments, another
 * generates reports, a third drives fraud detection.
 */
@Component
public class PaymentConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentConsumer.class);

    @KafkaListener(
            topics           = "${app.kafka.topics.payments}",
            groupId          = "payment-processor-group",
            containerFactory = "paymentListenerContainerFactory"
    )
    public void processPayment(
            @Payload PaymentEvent payment,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET)             long offset,
            Acknowledgment acknowledgment) {

        log.info("[PAYMENT] Processing payment [{}] for order [{}] amount=${} partition={} offset={}",
                payment.getPaymentId(), payment.getOrderId(),
                payment.getAmount(), partition, offset);

        try {
            // Simulate payment gateway call
            if (PaymentStatus.INITIATED == payment.getStatus()) {
                log.info("[PAYMENT] Initiating payment via {}", payment.getProvider());
                // paymentGateway.charge(payment);
            }
            acknowledgment.acknowledge();
            log.info("[PAYMENT] Payment [{}] processed successfully", payment.getPaymentId());
        } catch (Exception e) {
            log.error("[PAYMENT] Payment [{}] failed: {}", payment.getPaymentId(), e.getMessage());
            throw e;
        }
    }

    @KafkaListener(
            topics           = "${app.kafka.topics.payments-dlq}",
            groupId          = "payment-dlq-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void processDlqPayment(
            @Payload Object record,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET)             long offset,
            Acknowledgment acknowledgment) {

        log.warn("[PAYMENT-DLQ] Dead letter received at partition={} offset={}: {}",
                partition, offset, record);
        // Alert, store for manual review, trigger compensating transaction
        acknowledgment.acknowledge();
    }
}
