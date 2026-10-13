package com.example.dashboardservice.repository;

import com.example.dashboardservice.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, String> {

    // Used by TransactionEventListener to upsert/delete by the source record's own id,
    // so a correction (UPDATED/DELETED event) finds and fixes the right row instead of
    // this service only ever being able to append new ones.
    Optional<Transaction> findBySourceTransactionId(String sourceTransactionId);
    void deleteBySourceTransactionId(String sourceTransactionId);

    // --- Admin: aggregates across every user ---

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.occurredAt BETWEEN :start AND :end")
    BigDecimal sumAmountBetween(@Param("start") Instant start, @Param("end") Instant end);

    @Query(value = """
            SELECT date_trunc('week', occurred_at) AS periodStart, COALESCE(SUM(amount), 0) AS total
            FROM transactions
            WHERE occurred_at BETWEEN :start AND :end
            GROUP BY periodStart
            ORDER BY periodStart
            """, nativeQuery = true)
    List<PeriodTotal> weeklyTotalsAllUsers(@Param("start") Instant start, @Param("end") Instant end);

    @Query(value = """
            SELECT date_trunc('month', occurred_at) AS periodStart, COALESCE(SUM(amount), 0) AS total
            FROM transactions
            WHERE occurred_at BETWEEN :start AND :end
            GROUP BY periodStart
            ORDER BY periodStart
            """, nativeQuery = true)
    List<PeriodTotal> monthlyTotalsAllUsers(@Param("start") Instant start, @Param("end") Instant end);

    // --- Per-user: identical shape, scoped by userId so a user can never see anyone else's totals ---

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t " +
            "WHERE t.userId = :userId AND t.occurredAt BETWEEN :start AND :end")
    BigDecimal sumAmountForUserBetween(@Param("userId") String userId,
                                        @Param("start") Instant start,
                                        @Param("end") Instant end);

    @Query(value = """
            SELECT date_trunc('week', occurred_at) AS periodStart, COALESCE(SUM(amount), 0) AS total
            FROM transactions
            WHERE user_id = :userId AND occurred_at BETWEEN :start AND :end
            GROUP BY periodStart
            ORDER BY periodStart
            """, nativeQuery = true)
    List<PeriodTotal> weeklyTotalsForUser(@Param("userId") String userId,
                                           @Param("start") Instant start,
                                           @Param("end") Instant end);

    @Query(value = """
            SELECT date_trunc('month', occurred_at) AS periodStart, COALESCE(SUM(amount), 0) AS total
            FROM transactions
            WHERE user_id = :userId AND occurred_at BETWEEN :start AND :end
            GROUP BY periodStart
            ORDER BY periodStart
            """, nativeQuery = true)
    List<PeriodTotal> monthlyTotalsForUser(@Param("userId") String userId,
                                            @Param("start") Instant start,
                                            @Param("end") Instant end);

    interface PeriodTotal {
        Instant getPeriodStart();
        BigDecimal getTotal();
    }
}
