package com.example.transactionservice.repository;

import com.example.transactionservice.model.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, String> {

    Optional<Expense> findByIdAndUserId(String id, String userId);

    @Query("""
            SELECT e FROM Expense e
            WHERE e.userId = :userId
              AND (:from IS NULL OR e.date >= :from)
              AND (:to IS NULL OR e.date <= :to)
              AND (:category IS NULL OR e.category = :category)
            ORDER BY e.date DESC, e.createdAt DESC
            """)
    List<Expense> search(@Param("userId") String userId,
                          @Param("from") LocalDate from,
                          @Param("to") LocalDate to,
                          @Param("category") String category);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.userId = :userId")
    BigDecimal sumAllForUser(@Param("userId") String userId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e " +
            "WHERE e.userId = :userId AND e.date BETWEEN :from AND :to")
    BigDecimal sumForUserBetween(@Param("userId") String userId,
                                  @Param("from") LocalDate from,
                                  @Param("to") LocalDate to);

    // Powers both the monthly summary's "spending by category" breakdown and the budget
    // alert comparison — one query answers both needs.
    @Query("""
            SELECT e.category AS category, COALESCE(SUM(e.amount), 0) AS total
            FROM Expense e
            WHERE e.userId = :userId AND e.date BETWEEN :from AND :to
            GROUP BY e.category
            ORDER BY total DESC
            """)
    List<CategoryTotal> sumByCategoryForUserBetween(@Param("userId") String userId,
                                                      @Param("from") LocalDate from,
                                                      @Param("to") LocalDate to);

    interface CategoryTotal {
        String getCategory();
        BigDecimal getTotal();
    }
}
