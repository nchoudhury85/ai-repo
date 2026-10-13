package com.example.transactionservice.service;

import com.example.transactionservice.dto.BudgetLimitDtos.BudgetLimitRequest;
import com.example.transactionservice.dto.BudgetLimitDtos.BudgetLimitResponse;
import com.example.transactionservice.exception.ResourceNotFoundException;
import com.example.transactionservice.model.BudgetLimit;
import com.example.transactionservice.repository.BudgetLimitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BudgetService {

    private final BudgetLimitRepository budgetLimitRepository;

    public BudgetService(BudgetLimitRepository budgetLimitRepository) {
        this.budgetLimitRepository = budgetLimitRepository;
    }

    public List<BudgetLimitResponse> list(String userId) {
        return budgetLimitRepository.findByUserId(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    // Upsert by category: setting a limit for a category that already has one just updates
    // it, rather than erroring or creating a duplicate — matches how a user thinks about it
    // ("change my food budget to $350"), not how the database models it.
    @Transactional
    public BudgetLimitResponse upsert(String userId, BudgetLimitRequest request) {
        BudgetLimit budgetLimit = budgetLimitRepository.findByUserIdAndCategory(userId, request.getCategory())
                .orElseGet(() -> BudgetLimit.builder().userId(userId).category(request.getCategory()).build());

        budgetLimit.setMonthlyLimit(request.getMonthlyLimit());

        return toResponse(budgetLimitRepository.save(budgetLimit));
    }

    @Transactional
    public void delete(String userId, String id) {
        BudgetLimit budgetLimit = budgetLimitRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget limit not found"));
        budgetLimitRepository.delete(budgetLimit);
    }

    private BudgetLimitResponse toResponse(BudgetLimit budgetLimit) {
        return BudgetLimitResponse.builder()
                .id(budgetLimit.getId())
                .category(budgetLimit.getCategory())
                .monthlyLimit(budgetLimit.getMonthlyLimit())
                .build();
    }
}
