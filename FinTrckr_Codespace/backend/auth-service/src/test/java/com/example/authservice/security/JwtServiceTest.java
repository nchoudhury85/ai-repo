package com.example.authservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static RsaKeyMaterial newKey() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(g.generateKeyPair().getPrivate().getEncoded());
        return RsaKeyMaterial.fromPkcs8Pem("-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----");
    }

    @Test
    void roundTripCarriesIssuerKidAndClaims() throws Exception {
        RsaKeyMaterial keys = newKey();
        JwtService svc = new JwtService(keys, "https://auth.test", 60_000);
        String token = svc.generateAccessToken("user-1", "a@b.c", "ROLE_USER");

        Claims c = svc.parseAndValidate(token);
        assertEquals("user-1", c.getSubject());
        assertEquals("https://auth.test", c.getIssuer());
        assertEquals("access", c.get("type", String.class));
        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
        assertTrue(header.contains("\"alg\":\"RS256\"") && header.contains(keys.keyId()));
    }

    @Test
    void rejectsExpiredWrongIssuerForeignKeyAndHs256() throws Exception {
        RsaKeyMaterial keys = newKey();
        JwtService svc = new JwtService(keys, "https://auth.test", 60_000);

        assertThrows(JwtException.class, () -> svc.parseAndValidate(
                new JwtService(keys, "https://auth.test", -1_000).generateAccessToken("u", "a@b.c", "ROLE_USER")));
        assertThrows(JwtException.class, () -> svc.parseAndValidate(
                new JwtService(keys, "https://evil.test", 60_000).generateAccessToken("u", "a@b.c", "ROLE_USER")));
        assertThrows(JwtException.class, () -> svc.parseAndValidate(
                new JwtService(newKey(), "https://auth.test", 60_000).generateAccessToken("u", "a@b.c", "ROLE_USER")));

        // Algorithm confusion: an HS256 token "signed" with the public key bytes must not verify.
        String forged = Jwts.builder().subject("u").issuer("https://auth.test")
                .signWith(Keys.hmacShaKeyFor(keys.publicKey().getEncoded())).compact();
        assertThrows(JwtException.class, () -> svc.parseAndValidate(forged));
    }
}
