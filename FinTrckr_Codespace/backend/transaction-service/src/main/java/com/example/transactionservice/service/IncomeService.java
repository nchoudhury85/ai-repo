package com.example.transactionservice.service;

import com.example.transactionservice.dto.IncomeRequest;
import com.example.transactionservice.dto.IncomeResponse;
import com.example.transactionservice.event.TransactionEvent;
import com.example.transactionservice.event.TransactionEventPublisher;
import com.example.transactionservice.exception.ResourceNotFoundException;
import com.example.transactionservice.model.Income;
import com.example.transactionservice.repository.IncomeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class IncomeService {

    private final IncomeRepository incomeRepository;
    private final TransactionEventPublisher eventPublisher;

    public IncomeService(IncomeRepository incomeRepository, TransactionEventPublisher eventPublisher) {
        this.incomeRepository = incomeRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public IncomeResponse create(String userId, IncomeRequest request) {
        Income income = Income.builder()
                .userId(userId)
                .amount(request.getAmount())
                .date(request.getDate())
                .source(request.getSource())
                .category(request.getCategory())
                .build();

        income = incomeRepository.save(income);
        publishEvent(income, "CREATED");

        return toResponse(income);
    }

    public List<IncomeResponse> search(String userId, LocalDate from, LocalDate to, String category) {
        return incomeRepository.search(userId, from, to, category).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public IncomeResponse update(String userId, String id, IncomeRequest request) {
        Income income = incomeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Income entry not found"));

        income.setAmount(request.getAmount());
        income.setDate(request.getDate());
        income.setSource(request.getSource());
        income.setCategory(request.getCategory());
        income.setUpdatedAt(Instant.now());

        income = incomeRepository.save(income);
        // This is the fix for the gap flagged earlier: Dashboard Service now hears about the
        // corrected amount instead of silently drifting from the true total.
        publishEvent(income, "UPDATED");

        return toResponse(income);
    }

    @Transactional
    public void delete(String userId, String id) {
        Income income = incomeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Income entry not found"));

        incomeRepository.delete(income);
        publishEvent(income, "DELETED");
    }

    private void publishEvent(Income income, String action) {
        eventPublisher.publish(new TransactionEvent(
                UUID.randomUUID().toString(),
                income.getId(),
                income.getUserId(),
                "INCOME",
                action,
                income.getAmount(),
                income.getDate().atStartOfDay(ZoneOffset.UTC).toInstant(),
                Instant.now()));
    }

    private IncomeResponse toResponse(Income income) {
        return IncomeResponse.builder()
                .id(income.getId())
                .amount(income.getAmount())
                .date(income.getDate())
                .source(income.getSource())
                .category(income.getCategory())
                .build();
    }
}
