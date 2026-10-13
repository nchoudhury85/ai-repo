package com.example.transactionservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

public class BudgetLimitDtos {

    @Data
    public static class BudgetLimitRequest {
        @NotBlank
        @Size(max = 50)
        private String category;

        @NotNull
        @DecimalMin(value = "0.01", message = "Monthly limit must be greater than zero")
        @Digits(integer = 15, fraction = 2)
        private BigDecimal monthlyLimit;
    }

    @Data
    @Builder
    @AllArgsConstructor
    public static class BudgetLimitResponse {
        private String id;
        private String category;
        private BigDecimal monthlyLimit;
    }
}
