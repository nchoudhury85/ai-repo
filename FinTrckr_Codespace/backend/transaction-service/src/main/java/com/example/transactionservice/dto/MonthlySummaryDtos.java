package com.example.transactionservice.dto;

import java.math.BigDecimal;
import java.util.List;

public class MonthlySummaryDtos {

    public record CategoryAmount(String category, BigDecimal amount) {
    }

    public record BudgetAlert(String category, BigDecimal limit, BigDecimal spent, boolean exceeded) {
    }

    public record MonthlySummaryResponse(
            String month,               // "2026-09"
            BigDecimal totalIncome,
            BigDecimal totalExpense,
            BigDecimal balance,
            List<CategoryAmount> spendingByCategory,
            List<BudgetAlert> budgetAlerts // only categories that have a limit configured
    ) {
    }
}
