package com.security.keycloak.repository;

import com.security.keycloak.model.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    List<AuditEvent> findByUsernameOrderByTimestampDesc(String username);

    List<AuditEvent> findByEventTypeOrderByTimestampDesc(AuditEvent.EventType eventType);

    List<AuditEvent> findByTimestampAfterOrderByTimestampDesc(LocalDateTime after);

    @Query("SELECT a FROM AuditEvent a WHERE a.username = :username " +
           "AND a.timestamp > :after ORDER BY a.timestamp DESC")
    List<AuditEvent> findRecentByUser(String username, LocalDateTime after);

    long countByEventTypeAndTimestampAfter(AuditEvent.EventType eventType, LocalDateTime after);
}
