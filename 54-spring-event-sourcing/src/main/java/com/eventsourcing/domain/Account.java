package com.eventsourcing.domain;

import lombok.*;

import java.math.BigDecimal;

/**
 * In-memory Account aggregate rebuilt by replaying events.
 * Not a JPA entity — purely a domain model hydrated from the event log.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account {

    private String id;
    private String ownerName;
    private BigDecimal balance;
    private AccountStatus status;
    private long version;   // last applied sequence_no

    public void apply(AccountEvent event) {
        switch (event.getEventType()) {
            case "ACCOUNT_OPENED" -> {
                AccountOpenedPayload p = event.payloadAs(AccountOpenedPayload.class);
                this.id = event.getAggregateId();
                this.ownerName = p.ownerName();
                this.balance = p.initialDeposit();
                this.status = AccountStatus.ACTIVE;
            }
            case "MONEY_DEPOSITED" -> {
                MoneyDepositedPayload p = event.payloadAs(MoneyDepositedPayload.class);
                this.balance = this.balance.add(p.amount());
            }
            case "MONEY_WITHDRAWN" -> {
                MoneyWithdrawnPayload p = event.payloadAs(MoneyWithdrawnPayload.class);
                this.balance = this.balance.subtract(p.amount());
            }
            case "ACCOUNT_CLOSED" -> this.status = AccountStatus.CLOSED;
        }
        this.version = event.getSequenceNo();
    }

    public boolean isActive() {
        return AccountStatus.ACTIVE == this.status;
    }
}
