package com.example.dashboardservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

// This is deliberately thin — just enough to answer "how many users exist" and to let
// transactions reference a known user id. Auth Service remains the source of truth for
// everything else about a user (email verification, roles, profile edits).
@Entity
@Table(name = "user_profiles")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfile {

    @Id
    private String id; // same id Auth Service assigned

    @Column(nullable = false)
    private String email;

    private String name;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;
}
