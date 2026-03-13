package com.eventsourcing.domain;

import java.math.BigDecimal;

public record MoneyDepositedPayload(BigDecimal amount, String description) {}
