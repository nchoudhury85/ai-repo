package com.example.transactionservice.dto;

import java.math.BigDecimal;

public record OverviewResponse(
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance
) {
}
