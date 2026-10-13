package com.example.authservice.controller;

import com.example.authservice.dto.AuthResponse;
import com.example.authservice.dto.LoginRequest;
import com.example.authservice.dto.RegisterRequest;
import com.example.authservice.dto.ResendVerificationRequest;
import com.example.authservice.dto.VerifyEmailRequest;
import com.example.authservice.service.EmailVerificationService;
import com.example.authservice.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "refresh_token";
    private static final Duration REFRESH_COOKIE_MAX_AGE = Duration.ofDays(7);

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    public AuthController(AuthService authService, EmailVerificationService emailVerificationService) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        // 202, not 201-with-tokens: the account exists but isn't usable until verified.
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "VERIFICATION_REQUIRED",
                "message", "Check your email for a link to verify your address."));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verify(request.getToken());
        return ResponseEntity.ok(Map.of("status", "VERIFIED"));
    }

    // Always 202, whether or not the address exists / is already verified (no account probing).
    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resend(@Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resend(request.getEmail());
        return ResponseEntity.accepted().body(Map.of(
                "message", "If that address has an unverified account, a new link has been sent."));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.AuthResult result = authService.login(request);
        return withRefreshCookie(ResponseEntity.ok(), result.refreshToken())
                .body(result.response());
    }

    // Reads the refresh token ONLY from the httpOnly cookie — never from a request body or
    // query param, so it's never something client-side JS could read or leak even by accident.
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken) {
        if (refreshToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        AuthService.AuthResult result = authService.refresh(refreshToken);
        return withRefreshCookie(ResponseEntity.ok(), result.refreshToken())
                .body(result.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        ResponseCookie cleared = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(0)
                .build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cleared.toString()).build();
    }

    private <T> ResponseEntity.BodyBuilder withRefreshCookie(ResponseEntity.BodyBuilder builder, String rawRefreshToken) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, rawRefreshToken)
                .httpOnly(true)   // never readable by JavaScript — the whole point of this fix
                .secure(true)     // this service is HTTPS-only anyway; belt and suspenders
                .sameSite("Strict") // never sent on a cross-site request, which also covers CSRF here
                .path("/api/auth") // only sent back to the endpoints that actually need it
                .maxAge(REFRESH_COOKIE_MAX_AGE)
                .build();
        return builder.header(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
