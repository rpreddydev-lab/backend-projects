package com.eventsourcing.domain;

import java.math.BigDecimal;

public record MoneyWithdrawnPayload(BigDecimal amount, String description) {}
