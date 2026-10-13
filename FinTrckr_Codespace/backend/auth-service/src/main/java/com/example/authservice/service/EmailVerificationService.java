package com.example.authservice.service;

import com.example.authservice.event.UserEventPublisher;
import com.example.authservice.event.UserRegisteredEvent;
import com.example.authservice.exception.InvalidVerificationTokenException;
import com.example.authservice.mail.EmailSender;
import com.example.authservice.model.EmailVerificationToken;
import com.example.authservice.model.User;
import com.example.authservice.repository.EmailVerificationTokenRepository;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.security.TokenHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    static final Duration TOKEN_TTL = Duration.ofHours(24);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final EmailVerificationTokenRepository tokens;
    private final UserRepository users;
    private final EmailSender emailSender;
    private final UserEventPublisher events;
    private final AdminRoles adminRoles;
    private final String frontendBaseUrl;
    private final Clock clock;

    @Autowired // two constructors exist (one for tests); tell Spring which to use
    public EmailVerificationService(EmailVerificationTokenRepository tokens, UserRepository users,
                                    EmailSender emailSender, UserEventPublisher events, AdminRoles adminRoles,
                                    @Value("${app.frontend-base-url}") String frontendBaseUrl) {
        this(tokens, users, emailSender, events, adminRoles, frontendBaseUrl, Clock.systemUTC());
    }

    // Package-private: lets tests control time.
    EmailVerificationService(EmailVerificationTokenRepository tokens, UserRepository users,
                             EmailSender emailSender, UserEventPublisher events, AdminRoles adminRoles,
                             String frontendBaseUrl, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.emailSender = emailSender;
        this.events = events;
        this.adminRoles = adminRoles;
        this.frontendBaseUrl = frontendBaseUrl;
        this.clock = clock;
    }

    /** Creates a fresh token and emails the link. Returns false if throttled (sent too recently). */
    @Transactional
    public boolean sendVerification(User user) {
        Instant now = clock.instant();
        boolean tooSoon = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .map(t -> t.getCreatedAt().plus(RESEND_COOLDOWN).isAfter(now))
                .orElse(false);
        if (tooSoon) {
            return false;
        }

        String raw = TokenHasher.newRawToken();
        tokens.save(EmailVerificationToken.builder()
                .userId(user.getId())
                .tokenHash(TokenHasher.sha256Hex(raw))
                .expiresAt(now.plus(TOKEN_TTL))
                .createdAt(now)
                .build());

        // The token rides in the URL *fragment-free query* of a FRONTEND page, which then POSTs
        // it. A GET that consumed the token would be burned by email-scanner link prefetching.
        String link = UriComponentsBuilder.fromUriString(frontendBaseUrl)
                .path("/verify-email").queryParam("token", raw).build().toUriString();
        emailSender.sendVerificationEmail(user.getEmail(), user.getName(), link);
        return true;
    }

    /** Resend by address. Silent for unknown / already-verified / OAuth-only accounts so the
     *  endpoint can't be used to discover which emails are registered. */
    @Transactional
    public void resend(String email) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        users.findByEmail(normalized)
                .filter(u -> !u.isEmailVerified() && u.getPasswordHash() != null)
                .ifPresent(this::sendVerification);
    }

    @Transactional
    public void verify(String rawToken) {
        Instant now = clock.instant();
        EmailVerificationToken token = tokens.findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .orElseThrow(InvalidVerificationTokenException::new);

        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(now)) {
            throw new InvalidVerificationTokenException();
        }

        User user = users.findById(token.getUserId()).orElseThrow(InvalidVerificationTokenException::new);
        token.setUsedAt(now);
        tokens.save(token);

        if (user.isEmailVerified()) {
            return; // idempotent: a second valid link for an already-verified account is harmless
        }

        user.setEmailVerified(true);
        if (adminRoles.isBootstrapAdmin(user.getEmail())) {
            user.setRole(AdminRoles.ADMIN);
            log.warn("Bootstrap admin granted to userId={}", user.getId());
        }
        users.save(user);

        // Counted as a "registered user" only once the address is proven, so the admin
        // dashboard's user total isn't inflated by throwaway signups.
        events.publishUserRegistered(
                new UserRegisteredEvent(user.getId(), user.getEmail(), user.getName(), now));
    }
}
