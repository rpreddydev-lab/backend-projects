package com.kafka.masterclass.dlq;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeadLetterRepository extends JpaRepository<DeadLetterRecord, Long> {

    List<DeadLetterRecord> findByStatus(String status);

    List<DeadLetterRecord> findByTopic(String topic);

    @Query("SELECT d FROM DeadLetterRecord d WHERE d.status = 'PENDING' ORDER BY d.failedAt")
    List<DeadLetterRecord> findPendingRecords();

    boolean existsByMessageId(String messageId);
}
