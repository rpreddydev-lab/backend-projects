package com.eventsourcing.domain;

import java.math.BigDecimal;

/** Payload records — serialised into the event store JSON column. */
public class Payloads {
    private Payloads() {}

    public record AccountOpenedPayload(String ownerName, BigDecimal initialDeposit) {}
    public record MoneyDepositedPayload(BigDecimal amount, String description) {}
    public record MoneyWithdrawnPayload(BigDecimal amount, String description) {}
    public record AccountClosedPayload(String reason) {}
}
