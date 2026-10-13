package com.example.authservice.event;

import java.time.Instant;

// Kept intentionally small — this is a fact ("a user was registered"), not a full user
// record. Services that need more than id/email should ask, not assume this payload will grow.
public record UserRegisteredEvent(
        String userId,
        String email,
        String name,
        Instant registeredAt
) {
}
