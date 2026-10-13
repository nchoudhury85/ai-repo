package com.example.dashboardservice.controller;

import com.example.dashboardservice.dto.UserOverviewResponse;
import com.example.dashboardservice.service.UserDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard/user")
@PreAuthorize("isAuthenticated()") // any logged-in user — admin or not
public class UserDashboardController {

    private final UserDashboardService userDashboardService;

    public UserDashboardController(UserDashboardService userDashboardService) {
        this.userDashboardService = userDashboardService;
    }

    // Deliberately no {userId} path variable and no request param for one: the id always
    // comes from the validated JWT subject, so there is no way to pass someone else's id
    // and see their data (no IDOR). This is the only endpoint a non-admin ever calls.
    @GetMapping("/overview")
    public ResponseEntity<UserOverviewResponse> overview(Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(userDashboardService.getOverview(userId));
    }
}
