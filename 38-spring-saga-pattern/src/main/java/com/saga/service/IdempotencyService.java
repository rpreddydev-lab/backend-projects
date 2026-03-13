package com.saga.service;

import com.saga.model.ProcessedEvent;
import com.saga.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides idempotent processing: tracks which (eventId, consumer) pairs have
 * already been handled so that Kafka re-deliveries are ignored safely.
 */
@Service
public class IdempotencyService {

    private final ProcessedEventRepository processedEventRepository;

    public IdempotencyService(ProcessedEventRepository processedEventRepository) {
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional(readOnly = true)
    public boolean isAlreadyProcessed(String eventId, String consumer) {
        return processedEventRepository.existsByEventIdAndConsumer(eventId, consumer);
    }

    /**
     * Records the event as processed. Uses REQUIRES_NEW so it commits
     * independently and is visible even if the caller's transaction rolls back.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessed(String eventId, String consumer) {
        if (!processedEventRepository.existsByEventIdAndConsumer(eventId, consumer)) {
            processedEventRepository.save(new ProcessedEvent(eventId, consumer));
        }
    }
}
