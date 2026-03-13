package com.eventsourcing.domain;

import java.math.BigDecimal;

// Static imports are used to keep Account#apply readable
public record AccountOpenedPayload(String ownerName, BigDecimal initialDeposit) {}
