package com.example.authservice.controller;

import com.example.authservice.dto.RoleChangeRequest;
import com.example.authservice.model.User;
import com.example.authservice.service.AdminUserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    // Find a user by email so an admin doesn't need to know opaque ids.
    @GetMapping("/lookup")
    public ResponseEntity<Map<String, Object>> lookup(
            @RequestParam @jakarta.validation.constraints.Size(max = 254) String email) {
        User u = adminUserService.findByEmail(email);
        return ResponseEntity.ok(Map.of("id", u.getId(), "email", u.getEmail(),
                "role", u.getRole(), "emailVerified", u.isEmailVerified()));
    }

    @PutMapping("/{userId}/role")
    public ResponseEntity<Map<String, String>> changeRole(
            Authentication auth,
            @PathVariable @jakarta.validation.constraints.Size(max = 64) String userId,
            @Valid @RequestBody RoleChangeRequest request) {
        User updated = adminUserService.changeRole((String) auth.getPrincipal(), userId, request.getRole());
        return ResponseEntity.ok(Map.of("id", updated.getId(), "email", updated.getEmail(), "role", updated.getRole()));
    }
}
