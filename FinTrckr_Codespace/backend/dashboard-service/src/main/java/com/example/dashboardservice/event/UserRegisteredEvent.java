package com.example.dashboardservice.event;

import java.time.Instant;

public record UserRegisteredEvent(
        String userId,
        String email,
        String name,
        Instant registeredAt
) {
}
