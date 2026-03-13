package com.eventsourcing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class EventResponse {
    private Long id;
    private String aggregateId;
    private String eventType;
    private String payload;
    private long sequenceNo;
    private LocalDateTime occurredAt;
}
