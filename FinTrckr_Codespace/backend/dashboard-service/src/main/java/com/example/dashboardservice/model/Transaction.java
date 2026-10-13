package com.example.dashboardservice.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

// "Money handled" = the absolute value of every transaction moving through a user's
// connected accounts (spend, income, transfers) — not a net balance. Swap the ingestion
// source (bank sync, Rocket-Money-style connectors, manual entry) without changing the
// aggregation logic below, since it only cares about amount + userId + occurredAt.
@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_transactions_user_occurred", columnList = "user_id, occurred_at"),
        @Index(name = "idx_transactions_occurred", columnList = "occurred_at")
}, uniqueConstraints = @UniqueConstraint(columnNames = "source_transaction_id"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    // The Income/Expense row's own id in transaction-service. This is what lets an UPDATED
    // or DELETED event find and correct the right row here instead of this service only ever
    // being able to append — the fix for the create-only gap flagged earlier.
    @Column(name = "source_transaction_id", nullable = false)
    private String sourceTransactionId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
}
