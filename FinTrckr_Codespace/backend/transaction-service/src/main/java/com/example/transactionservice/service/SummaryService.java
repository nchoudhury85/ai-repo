package com.example.transactionservice.service;

import com.example.transactionservice.dto.MonthlySummaryDtos.BudgetAlert;
import com.example.transactionservice.dto.MonthlySummaryDtos.CategoryAmount;
import com.example.transactionservice.dto.MonthlySummaryDtos.MonthlySummaryResponse;
import com.example.transactionservice.dto.OverviewResponse;
import com.example.transactionservice.model.BudgetLimit;
import com.example.transactionservice.repository.BudgetLimitRepository;
import com.example.transactionservice.repository.ExpenseRepository;
import com.example.transactionservice.repository.IncomeRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SummaryService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetLimitRepository budgetLimitRepository;

    public SummaryService(IncomeRepository incomeRepository, ExpenseRepository expenseRepository,
                           BudgetLimitRepository budgetLimitRepository) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.budgetLimitRepository = budgetLimitRepository;
    }

    public OverviewResponse getOverview(String userId) {
        BigDecimal totalIncome = incomeRepository.sumAllForUser(userId);
        BigDecimal totalExpense = expenseRepository.sumAllForUser(userId);
        return new OverviewResponse(totalIncome, totalExpense, totalIncome.subtract(totalExpense));
    }

    public MonthlySummaryResponse getMonthlySummary(String userId, YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();

        BigDecimal totalIncome = incomeRepository.sumForUserBetween(userId, from, to);
        BigDecimal totalExpense = expenseRepository.sumForUserBetween(userId, from, to);
        BigDecimal balance = totalIncome.subtract(totalExpense);

        List<ExpenseRepository.CategoryTotal> categoryTotals =
                expenseRepository.sumByCategoryForUserBetween(userId, from, to);

        List<CategoryAmount> spendingByCategory = categoryTotals.stream()
                .map(row -> new CategoryAmount(row.getCategory(), row.getTotal()))
                .toList();

        List<BudgetAlert> budgetAlerts = buildBudgetAlerts(userId, categoryTotals);

        return new MonthlySummaryResponse(month.toString(), totalIncome, totalExpense, balance,
                spendingByCategory, budgetAlerts);
    }

    private List<BudgetAlert> buildBudgetAlerts(String userId, List<ExpenseRepository.CategoryTotal> categoryTotals) {
        List<BudgetLimit> limits = budgetLimitRepository.findByUserId(userId);
        if (limits.isEmpty()) {
            return List.of();
        }

        Map<String, BigDecimal> spentByCategory = categoryTotals.stream()
                .collect(Collectors.toMap(
                        ExpenseRepository.CategoryTotal::getCategory,
                        ExpenseRepository.CategoryTotal::getTotal));

        // Every configured limit gets a row, even at $0 spent — a user checking their budgets
        // page should see all of them, not just the ones currently in trouble.
        return limits.stream()
                .map((BudgetLimit limit) -> {
                    BigDecimal spent = spentByCategory.getOrDefault(limit.getCategory(), BigDecimal.ZERO);
                    boolean exceeded = spent.compareTo(limit.getMonthlyLimit()) > 0;
                    return new BudgetAlert(limit.getCategory(), limit.getMonthlyLimit(), spent, exceeded);
                })
                .toList();
    }
}
