package com.example.transactionservice.repository;

import com.example.transactionservice.model.BudgetLimit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetLimitRepository extends JpaRepository<BudgetLimit, String> {
    List<BudgetLimit> findByUserId(String userId);
    Optional<BudgetLimit> findByUserIdAndCategory(String userId, String category);
    Optional<BudgetLimit> findByIdAndUserId(String id, String userId);
}
