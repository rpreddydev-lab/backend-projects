package com.kafka.masterclass.service;

import com.kafka.masterclass.dlq.DeadLetterRecord;
import com.kafka.masterclass.dlq.DeadLetterRepository;
import com.kafka.masterclass.dto.CreateOrderRequest;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import com.kafka.masterclass.producer.FanOutProducer;
import com.kafka.masterclass.producer.OrderProducer;
import com.kafka.masterclass.producer.TransactionalOrderProducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Order Service — application-layer orchestrator.
 * Delegates to producers and manages the order lifecycle.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderProducer               orderProducer;
    private final TransactionalOrderProducer  transactionalProducer;
    private final FanOutProducer              fanOutProducer;
    private final DeadLetterRepository        dlqRepository;

    public OrderService(OrderProducer orderProducer,
                        TransactionalOrderProducer transactionalProducer,
                        FanOutProducer fanOutProducer,
                        DeadLetterRepository dlqRepository) {
        this.orderProducer         = orderProducer;
        this.transactionalProducer = transactionalProducer;
        this.fanOutProducer        = fanOutProducer;
        this.dlqRepository         = dlqRepository;
    }

    /** Simple async publish */
    public String createOrder(CreateOrderRequest req) {
        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .quantity(req.getQuantity())
                .price(req.getPrice())
                .status(OrderStatus.CREATED)
                .region(req.getRegion())
                .correlationId(UUID.randomUUID().toString())
                .build();

        orderProducer.sendOrderAsync(order);
        log.info("[SERVICE] Order [{}] queued for async publish", order.getOrderId());
        return order.getOrderId();
    }

    /** Transactional fan-out across 5 topics */
    public String createOrderWithFanOut(CreateOrderRequest req) {
        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .quantity(req.getQuantity())
                .price(req.getPrice())
                .status(OrderStatus.CREATED)
                .region(req.getRegion())
                .correlationId(UUID.randomUUID().toString())
                .build();

        fanOutProducer.fanOut(order);
        log.info("[SERVICE] Order [{}] fanned out transactionally", order.getOrderId());
        return order.getOrderId();
    }

    /** Transactional — order + notification in one atomic transaction */
    public String createOrderTransactional(CreateOrderRequest req) {
        OrderEvent order = OrderEvent.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .quantity(req.getQuantity())
                .price(req.getPrice())
                .status(OrderStatus.CREATED)
                .correlationId(UUID.randomUUID().toString())
                .build();

        transactionalProducer.publishOrderWithNotification(order, req.getCustomerId());
        log.info("[SERVICE] Order [{}] published transactionally", order.getOrderId());
        return order.getOrderId();
    }

    /** List pending DLQ records */
    public List<DeadLetterRecord> getDlqRecords() {
        return dlqRepository.findPendingRecords();
    }

    /** Manually replay a DLQ record */
    public void replayDlqRecord(Long id) {
        dlqRepository.findById(id).ifPresent(record -> {
            log.info("[DLQ-REPLAY] Replaying DLQ record id={} messageId={}", id, record.getMessageId());
            // In production: deserialize payload, republish to original topic
            record.setStatus("REPLAYED");
            record.setReplayedAt(LocalDateTime.now());
            dlqRepository.save(record);
        });
    }
}
