package com.example.authservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Map;

// Access tokens only. Refresh tokens are opaque, server-side revocable values
// (RefreshTokenService). Access tokens are signed RS256 with a private key that only this
// service holds; other services verify via the JWKS endpoint and can never mint tokens.
@Service
public class JwtService {

    private final RsaKeyMaterial keys;
    private final String issuer;
    private final long accessTokenExpirationMs;

    public JwtService(
            RsaKeyMaterial keys,
            @Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.access-token-expiration-ms}") long accessTokenExpirationMs) {
        this.keys = keys;
        this.issuer = issuer;
        this.accessTokenExpirationMs = accessTokenExpirationMs;
    }

    public String generateAccessToken(String subjectUserId, String email, String role) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpirationMs);
        return Jwts.builder()
                .header().keyId(keys.keyId()).and()
                .issuer(issuer)
                .subject(subjectUserId)
                .claims(Map.of("email", email, "role", role, "type", "access"))
                .issuedAt(now)
                .expiration(expiry)
                .signWith(keys.privateKey(), Jwts.SIG.RS256)
                .compact();
    }

    public long getAccessTokenExpirationMs() {
        return accessTokenExpirationMs;
    }

    public Claims parseAndValidate(String token) {
        // Throws JwtException (expired, malformed, bad signature, wrong issuer).
        // verifyWith(PublicKey) only accepts RSA-family algorithms, so an HS256/none token is rejected.
        return Jwts.parser()
                .verifyWith(keys.publicKey())
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserId(String token) {
        return parseAndValidate(token).getSubject();
    }
}
