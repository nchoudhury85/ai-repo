package com.example.transactionservice.controller;

import jakarta.validation.constraints.Size;
import com.example.transactionservice.dto.IncomeRequest;
import com.example.transactionservice.dto.IncomeResponse;
import com.example.transactionservice.service.IncomeService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/transactions/income")
public class IncomeController {

    private final IncomeService incomeService;

    public IncomeController(IncomeService incomeService) {
        this.incomeService = incomeService;
    }

    @PostMapping
    public ResponseEntity<IncomeResponse> create(Authentication auth, @Valid @RequestBody IncomeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(incomeService.create(userId(auth), request));
    }

    @GetMapping
    public ResponseEntity<List<IncomeResponse>> search(
            Authentication auth,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Size(max = 50) String category) {
        return ResponseEntity.ok(incomeService.search(userId(auth), from, to, category));
    }

    @PutMapping("/{id}")
    public ResponseEntity<IncomeResponse> update(Authentication auth, @PathVariable String id,
                                                  @Valid @RequestBody IncomeRequest request) {
        return ResponseEntity.ok(incomeService.update(userId(auth), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable String id) {
        incomeService.delete(userId(auth), id);
        return ResponseEntity.noContent().build();
    }

    private String userId(Authentication auth) {
        return (String) auth.getPrincipal();
    }
}
