package com.example.dashboardservice.controller;

import com.example.dashboardservice.dto.AdminOverviewResponse;
import com.example.dashboardservice.service.AdminDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard/admin")
@PreAuthorize("hasRole('ADMIN')") // applies to every method in this controller
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    public AdminDashboardController(AdminDashboardService adminDashboardService) {
        this.adminDashboardService = adminDashboardService;
    }

    // Total user count, money handled this week/month across ALL users, plus trend series.
    // A non-admin JWT gets a 403 here — checked before this method body ever runs.
    @GetMapping("/overview")
    public ResponseEntity<AdminOverviewResponse> overview() {
        return ResponseEntity.ok(adminDashboardService.getOverview());
    }
}
