package com.example.transactionservice.service;

import com.example.transactionservice.dto.ExpenseRequest;
import com.example.transactionservice.dto.ExpenseResponse;
import com.example.transactionservice.event.TransactionEvent;
import com.example.transactionservice.event.TransactionEventPublisher;
import com.example.transactionservice.exception.ResourceNotFoundException;
import com.example.transactionservice.model.Expense;
import com.example.transactionservice.repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final TransactionEventPublisher eventPublisher;

    public ExpenseService(ExpenseRepository expenseRepository, TransactionEventPublisher eventPublisher) {
        this.expenseRepository = expenseRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ExpenseResponse create(String userId, ExpenseRequest request) {
        Expense expense = Expense.builder()
                .userId(userId)
                .amount(request.getAmount())
                .date(request.getDate())
                .merchant(request.getMerchant())
                .category(request.getCategory())
                .build();

        expense = expenseRepository.save(expense);
        publishEvent(expense, "CREATED");

        return toResponse(expense);
    }

    public List<ExpenseResponse> search(String userId, LocalDate from, LocalDate to, String category) {
        return expenseRepository.search(userId, from, to, category).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ExpenseResponse update(String userId, String id, ExpenseRequest request) {
        Expense expense = expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense entry not found"));

        expense.setAmount(request.getAmount());
        expense.setDate(request.getDate());
        expense.setMerchant(request.getMerchant());
        expense.setCategory(request.getCategory());
        expense.setUpdatedAt(Instant.now());

        expense = expenseRepository.save(expense);
        publishEvent(expense, "UPDATED");

        return toResponse(expense);
    }

    @Transactional
    public void delete(String userId, String id) {
        Expense expense = expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense entry not found"));

        expenseRepository.delete(expense);
        publishEvent(expense, "DELETED");
    }

    private void publishEvent(Expense expense, String action) {
        eventPublisher.publish(new TransactionEvent(
                UUID.randomUUID().toString(),
                expense.getId(),
                expense.getUserId(),
                "EXPENSE",
                action,
                expense.getAmount(),
                expense.getDate().atStartOfDay(ZoneOffset.UTC).toInstant(),
                Instant.now()));
    }

    private ExpenseResponse toResponse(Expense expense) {
        return ExpenseResponse.builder()
                .id(expense.getId())
                .amount(expense.getAmount())
                .date(expense.getDate())
                .merchant(expense.getMerchant())
                .category(expense.getCategory())
                .build();
    }
}
