package com.example.dashboardservice.event;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionEvent(
        String eventId,
        String sourceTransactionId,
        String userId,
        String transactionType,
        String action,       // "CREATED", "UPDATED", "DELETED"
        BigDecimal amount,
        Instant occurredAt,
        Instant eventTime
) {
}
