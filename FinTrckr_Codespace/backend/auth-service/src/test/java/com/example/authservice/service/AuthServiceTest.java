package com.example.authservice.service;

import com.example.authservice.dto.LoginRequest;
import com.example.authservice.dto.RegisterRequest;
import com.example.authservice.exception.EmailAlreadyInUseException;
import com.example.authservice.exception.EmailNotVerifiedException;
import com.example.authservice.exception.InvalidCredentialsException;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.security.JwtService;
import com.example.authservice.security.RefreshTokenService;
import com.example.authservice.security.RsaKeyMaterial;
import com.example.authservice.testsupport.FakeRepos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.security.KeyPairGenerator;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Needs the Spring/JJWT classpath (mvn test) — not executed in the sandbox this was written in. */
class AuthServiceTest {

    FakeRepos.Users users;
    List<User> verificationRequestedFor;
    List<String> issuedRefreshFor;
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost: fast tests
    AuthService service;

    @BeforeEach
    void setUp() throws Exception {
        users = new FakeRepos.Users();
        verificationRequestedFor = new ArrayList<>();
        issuedRefreshFor = new ArrayList<>();

        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(g.generateKeyPair().getPrivate().getEncoded());
        JwtService jwt = new JwtService(
                RsaKeyMaterial.fromPkcs8Pem("-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----"),
                "https://auth.test", 60_000);

        RefreshTokenService refresh = new RefreshTokenService(null, 0) {
            @Override public String issue(String userId) { issuedRefreshFor.add(userId); return "raw-refresh"; }
        };
        EmailVerificationService verification = new EmailVerificationService(null, null, null, null, null, "https://app.test") {
            @Override public boolean sendVerification(User u) { verificationRequestedFor.add(u); return true; }
        };
        service = new AuthService(users.repo, encoder, jwt, refresh, verification);
    }

    private RegisterRequest reg(String email) {
        RegisterRequest r = new RegisterRequest();
        r.setEmail(email); r.setPassword("correct horse"); r.setName("N");
        return r;
    }

    private LoginRequest login(String email, String pw) {
        LoginRequest r = new LoginRequest();
        r.setEmail(email); r.setPassword(pw);
        return r;
    }

    @Test
    void registerCreatesUnverifiedAccountSendsLinkAndIssuesNoTokens() {
        service.register(reg(" New@Example.com "));
        User u = users.byId.values().iterator().next();
        assertEquals("new@example.com", u.getEmail());
        assertFalse(u.isEmailVerified());
        assertTrue(encoder.matches("correct horse", u.getPasswordHash()));
        assertEquals(List.of(u), verificationRequestedFor);
        assertTrue(issuedRefreshFor.isEmpty(), "no session before the address is verified");
    }

    @Test
    void duplicateEmailIsRejected() {
        service.register(reg("dup@example.com"));
        assertThrows(EmailAlreadyInUseException.class, () -> service.register(reg("DUP@example.com")));
    }

    @Test
    void unverifiedUserCannotLogInEvenWithTheRightPassword() {
        service.register(reg("a@example.com"));
        assertThrows(EmailNotVerifiedException.class, () -> service.login(login("a@example.com", "correct horse")));
        assertTrue(issuedRefreshFor.isEmpty());
    }

    @Test
    void wrongPasswordOnAnUnverifiedAccountDoesNotRevealItIsUnverified() {
        service.register(reg("a@example.com"));
        assertThrows(InvalidCredentialsException.class, () -> service.login(login("a@example.com", "wrong password")));
    }

    @Test
    void verifiedUserLogsInAndGetsBothTokens() {
        service.register(reg("a@example.com"));
        users.byId.values().iterator().next().setEmailVerified(true);
        var result = service.login(login("a@example.com", "correct horse"));
        assertNotNull(result.response().getAccessToken());
        assertEquals("raw-refresh", result.refreshToken());
    }

    @Test
    void googleOnlyAccountCannotUsePasswordLogin() {
        users.add(User.builder().email("g@example.com").provider(AuthProvider.GOOGLE).emailVerified(true).build());
        assertThrows(InvalidCredentialsException.class, () -> service.login(login("g@example.com", "anything")));
    }
}
