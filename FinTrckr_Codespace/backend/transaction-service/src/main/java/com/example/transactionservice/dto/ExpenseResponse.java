package com.example.transactionservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
public class ExpenseResponse {
    private String id;
    private BigDecimal amount;
    private LocalDate date;
    private String merchant;
    private String category;
}
