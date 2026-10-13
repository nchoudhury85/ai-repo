package com.example.authservice.service;

import com.example.authservice.event.UserEventPublisher;
import com.example.authservice.event.UserRegisteredEvent;
import com.example.authservice.exception.InvalidVerificationTokenException;
import com.example.authservice.mail.EmailSender;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.security.TokenHasher;
import com.example.authservice.testsupport.FakeRepos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class EmailVerificationServiceTest {

    /** Clock the test can move forward. */
    static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        void advance(Duration d) { now.updateAndGet(i -> i.plus(d)); }
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId z) { return this; }
        @Override public Instant instant() { return now.get(); }
    }

    FakeRepos.Users users;
    FakeRepos.Tokens tokens;
    MutableClock clock;
    List<String[]> sent;              // {to, link}
    List<UserRegisteredEvent> events;
    EmailVerificationService service;

    @BeforeEach
    void setUp() {
        users = new FakeRepos.Users();
        tokens = new FakeRepos.Tokens();
        clock = new MutableClock();
        sent = new ArrayList<>();
        events = new ArrayList<>();
        EmailSender sender = (to, name, link) -> sent.add(new String[]{to, link});
        UserEventPublisher publisher = new UserEventPublisher(null, "t") {
            @Override public void publishUserRegistered(UserRegisteredEvent e) { events.add(e); }
        };
        service = new EmailVerificationService(tokens.repo, users.repo, sender, publisher,
                new AdminRoles("boss@example.com"), "https://app.test", clock);
    }

    private User newLocalUser(String email) {
        return users.add(User.builder().email(email).name("N").passwordHash("h").provider(AuthProvider.LOCAL).build());
    }

    private String lastRawToken() {
        Matcher m = Pattern.compile("token=([\\w-]+)").matcher(sent.get(sent.size() - 1)[1]);
        assertTrue(m.find());
        return m.group(1);
    }

    @Test
    void sendsLinkToFrontendPageAndStoresOnlyTheHash() {
        User u = newLocalUser("a@example.com");
        assertTrue(service.sendVerification(u));
        assertEquals("a@example.com", sent.get(0)[0]);
        assertTrue(sent.get(0)[1].startsWith("https://app.test/verify-email?token="));
        String raw = lastRawToken();
        assertEquals(1, tokens.byId.size());
        var stored = tokens.byId.values().iterator().next();
        assertEquals(TokenHasher.sha256Hex(raw), stored.getTokenHash());
        assertNotEquals(raw, stored.getTokenHash());
    }

    @Test
    void verifyMarksUserVerifiedPublishesEventOnceAndConsumesToken() {
        User u = newLocalUser("a@example.com");
        service.sendVerification(u);
        String raw = lastRawToken();

        service.verify(raw);

        assertTrue(users.byId.get(u.getId()).isEmailVerified());
        assertEquals(1, events.size());
        assertEquals(u.getId(), events.get(0).userId());
        assertThrows(InvalidVerificationTokenException.class, () -> service.verify(raw), "single use");
        assertEquals(1, events.size());
    }

    @Test
    void unknownAndExpiredTokensAreRejected() {
        User u = newLocalUser("a@example.com");
        service.sendVerification(u);
        String raw = lastRawToken();

        assertThrows(InvalidVerificationTokenException.class, () -> service.verify("not-a-real-token"));

        clock.advance(Duration.ofHours(24).plusSeconds(1));
        assertThrows(InvalidVerificationTokenException.class, () -> service.verify(raw));
        assertFalse(users.byId.get(u.getId()).isEmailVerified());
        assertTrue(events.isEmpty());
    }

    @Test
    void tokenStillWorksJustBeforeExpiry() {
        User u = newLocalUser("a@example.com");
        service.sendVerification(u);
        String raw = lastRawToken();
        clock.advance(Duration.ofHours(23).plusMinutes(59));
        service.verify(raw);
        assertTrue(users.byId.get(u.getId()).isEmailVerified());
    }

    @Test
    void bootstrapAdminEmailBecomesAdminOnlyAfterVerification() {
        User boss = newLocalUser("boss@example.com");
        User other = newLocalUser("other@example.com");
        assertEquals("ROLE_USER", boss.getRole());   // registering the address grants nothing

        service.sendVerification(boss);
        service.verify(lastRawToken());
        service.sendVerification(other);
        service.verify(lastRawToken());

        assertEquals("ROLE_ADMIN", users.byId.get(boss.getId()).getRole());
        assertEquals("ROLE_USER", users.byId.get(other.getId()).getRole());
    }

    @Test
    void resendIsThrottledThenAllowedAfterCooldown() {
        User u = newLocalUser("a@example.com");
        assertTrue(service.sendVerification(u));
        assertFalse(service.sendVerification(u), "second send inside the cooldown is refused");
        assertEquals(1, sent.size());
        clock.advance(Duration.ofSeconds(61));
        assertTrue(service.sendVerification(u));
        assertEquals(2, sent.size());
    }

    @Test
    void resendIsSilentForUnknownVerifiedAndGoogleOnlyAccounts() {
        User verified = newLocalUser("v@example.com");
        verified.setEmailVerified(true);
        users.add(User.builder().email("g@example.com").provider(AuthProvider.GOOGLE).providerId("p").build());

        service.resend("nobody@example.com");
        service.resend("v@example.com");
        service.resend("g@example.com");
        assertTrue(sent.isEmpty());

        newLocalUser("a@example.com");
        service.resend(" A@EXAMPLE.COM ");
        assertEquals(1, sent.size(), "address matching is trimmed and case-insensitive");
    }
}
