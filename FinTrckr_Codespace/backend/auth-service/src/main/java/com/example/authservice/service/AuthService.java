package com.example.authservice.service;

import com.example.authservice.dto.AuthResponse;
import com.example.authservice.dto.LoginRequest;
import com.example.authservice.dto.RegisterRequest;
import com.example.authservice.exception.EmailNotVerifiedException;
import com.example.authservice.exception.EmailAlreadyInUseException;
import com.example.authservice.exception.InvalidCredentialsException;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.security.JwtService;
import com.example.authservice.security.RefreshTokenService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final EmailVerificationService emailVerificationService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                        RefreshTokenService refreshTokenService, EmailVerificationService emailVerificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public void register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyInUseException(normalizedEmail);
        }

        User user = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .provider(AuthProvider.LOCAL)
                .build();

        user = userRepository.save(user);

        // No tokens are issued here: the account can't be used until the address is proven.
        // user.registered is published on verification, not now.
        emailVerificationService.sendVerification(user);
    }

    public AuthResult login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (user.getPasswordHash() == null) {
            // Account exists but was created via OAuth2 — no local password to check against.
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        // Checked AFTER the password so a wrong password never reveals that an account exists
        // or is unverified; only someone who knows the password learns it is unverified.
        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        return issueTokens(user);
    }

    /** Exchanges a valid, rotated refresh token for a fresh access token (and a fresh refresh
     * token, via rotation). Throws InvalidRefreshTokenException if the presented token is
     * missing, expired, revoked, or unknown — RefreshTokenService.rotate() does that check. */
    public AuthResult refresh(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotate(rawRefreshToken);

        User user = userRepository.findById(rotation.userId())
                .orElseThrow(InvalidCredentialsException::new);

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());

        AuthResponse response = AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getAccessTokenExpirationMs())
                .email(user.getEmail())
                .name(user.getName())
                .build();

        return new AuthResult(response, rotation.newRawToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    private AuthResult issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String rawRefreshToken = refreshTokenService.issue(user.getId());

        AuthResponse response = AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getAccessTokenExpirationMs())
                .email(user.getEmail())
                .name(user.getName())
                .build();

        return new AuthResult(response, rawRefreshToken);
    }

    /** Pairs the JSON body with the raw refresh token so the controller can put the token
     * straight into an httpOnly cookie instead of the response body. */
    public record AuthResult(AuthResponse response, String refreshToken) {
    }
}
