package com.example.transactionservice.event;

import java.math.BigDecimal;
import java.time.Instant;

// Replaces the old create-only TransactionRecordedEvent. Every income/expense create, edit,
// and delete now emits one of these, carrying the CURRENT state of the record (not a delta).
// Consumers (Dashboard Service) upsert/delete by sourceTransactionId, so the aggregate always
// reflects the latest known amount regardless of how many times a record was corrected — no
// running-total arithmetic to get wrong on the consumer side.
public record TransactionEvent(
        String eventId,              // unique per event, for consumer-side dedup/logging
        String sourceTransactionId,  // the Income/Expense row's own id — the correction key
        String userId,
        String transactionType,      // "INCOME" or "EXPENSE"
        String action,               // "CREATED", "UPDATED", or "DELETED"
        BigDecimal amount,           // current amount; ignored by consumers on DELETED
        Instant occurredAt,          // the transaction's business date (midnight UTC)
        Instant eventTime            // when this event was emitted
) {
}
