package com.example.transactionservice.repository;

import com.example.transactionservice.model.Income;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<Income, String> {

    // findById scoped to userId prevents one user from editing/deleting/viewing another's
    // row even if they guess a valid id — every controller method calls this, never plain findById.
    Optional<Income> findByIdAndUserId(String id, String userId);

    @Query("""
            SELECT i FROM Income i
            WHERE i.userId = :userId
              AND (:from IS NULL OR i.date >= :from)
              AND (:to IS NULL OR i.date <= :to)
              AND (:category IS NULL OR i.category = :category)
            ORDER BY i.date DESC, i.createdAt DESC
            """)
    List<Income> search(@Param("userId") String userId,
                         @Param("from") LocalDate from,
                         @Param("to") LocalDate to,
                         @Param("category") String category);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i WHERE i.userId = :userId")
    BigDecimal sumAllForUser(@Param("userId") String userId);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i " +
            "WHERE i.userId = :userId AND i.date BETWEEN :from AND :to")
    BigDecimal sumForUserBetween(@Param("userId") String userId,
                                  @Param("from") LocalDate from,
                                  @Param("to") LocalDate to);
}
