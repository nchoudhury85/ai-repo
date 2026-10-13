package com.example.transactionservice.controller;

import com.example.transactionservice.dto.MonthlySummaryDtos.MonthlySummaryResponse;
import com.example.transactionservice.dto.OverviewResponse;
import com.example.transactionservice.service.SummaryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/transactions")
public class SummaryController {

    private final SummaryService summaryService;

    public SummaryController(SummaryService summaryService) {
        this.summaryService = summaryService;
    }

    // All-time total income, total expense, and remaining balance.
    @GetMapping("/overview")
    public ResponseEntity<OverviewResponse> overview(Authentication auth) {
        return ResponseEntity.ok(summaryService.getOverview((String) auth.getPrincipal()));
    }

    // Monthly spending patterns: totals, spend-by-category breakdown, and budget alerts.
    // ?month=2026-09 — defaults to the current month if omitted.
    @GetMapping("/summary")
    public ResponseEntity<MonthlySummaryResponse> monthlySummary(
            Authentication auth,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        YearMonth target = month != null ? month : YearMonth.now();
        return ResponseEntity.ok(summaryService.getMonthlySummary((String) auth.getPrincipal(), target));
    }
}
