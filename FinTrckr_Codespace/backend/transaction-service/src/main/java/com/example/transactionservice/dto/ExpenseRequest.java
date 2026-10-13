package com.example.transactionservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ExpenseRequest {

    @NotNull
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 15, fraction = 2, message = "Amount must have at most 15 whole digits and 2 decimals")
    private BigDecimal amount;

    @NotNull
    @PastOrPresent(message = "Date can't be in the future")
    private LocalDate date;

    @NotBlank
    @Size(max = 100)
    private String merchant;

    @NotBlank
    @Size(max = 50)
    private String category;
}
