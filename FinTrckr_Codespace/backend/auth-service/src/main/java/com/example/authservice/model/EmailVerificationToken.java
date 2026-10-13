package com.example.authservice.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** One-time email-verification token. Only the SHA-256 of the raw value is stored. */
@Entity
@Table(name = "email_verification_tokens", indexes = {
        @Index(name = "idx_evt_token_hash", columnList = "token_hash", unique = true),
        @Index(name = "idx_evt_user", columnList = "user_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailVerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @ToString.Exclude
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
