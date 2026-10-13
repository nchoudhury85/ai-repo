package com.example.authservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.ToString;

// No refreshToken field here on purpose: it never appears in a JSON response or any
// JS-readable location now. It's set directly as an httpOnly cookie by the controller,
// which is the fix for the earlier query-param/JSON exposure gap.
@Data
@Builder
@AllArgsConstructor
public class AuthResponse {
    @ToString.Exclude // a live bearer credential; keep it out of any log line
    private String accessToken;
    private String tokenType;
    private long expiresInMs;
    private String email;
    private String name;
}
