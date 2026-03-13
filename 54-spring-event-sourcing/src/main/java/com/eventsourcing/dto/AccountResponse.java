package com.eventsourcing.dto;

import com.eventsourcing.domain.AccountStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountResponse {
    private String id;
    private String ownerName;
    private BigDecimal balance;
    private AccountStatus status;
    private long version;
}
