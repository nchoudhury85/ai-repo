package com.example.transactionservice.controller;

import com.example.transactionservice.dto.BudgetLimitDtos.BudgetLimitRequest;
import com.example.transactionservice.dto.BudgetLimitDtos.BudgetLimitResponse;
import com.example.transactionservice.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetLimitResponse>> list(Authentication auth) {
        return ResponseEntity.ok(budgetService.list(userId(auth)));
    }

    // Upsert: same endpoint sets a new limit or changes an existing one for that category.
    @PutMapping
    public ResponseEntity<BudgetLimitResponse> upsert(Authentication auth, @Valid @RequestBody BudgetLimitRequest request) {
        return ResponseEntity.ok(budgetService.upsert(userId(auth), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable String id) {
        budgetService.delete(userId(auth), id);
        return ResponseEntity.noContent().build();
    }

    private String userId(Authentication auth) {
        return (String) auth.getPrincipal();
    }
}
