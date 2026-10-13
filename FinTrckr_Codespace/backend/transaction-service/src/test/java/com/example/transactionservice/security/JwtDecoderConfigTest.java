package com.example.transactionservice.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.net.InetSocketAddress;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end for the real decoder: a local server plays auth-service's JWKS endpoint (plain
 * HTTP here; the TLS/truststore path is covered by TruststoreSslContextTest) and the tests
 * sign tokens the way auth-service does. Needs the Spring Security classpath (mvn test).
 */
class JwtDecoderConfigTest {

    static final String ISSUER = "https://auth.test";

    HttpServer jwks;
    RSAKey signingKey;
    JwtDecoder decoder;

    @BeforeEach
    void setUp() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("kid-1").generate();
        String body = new JWKSet(signingKey.toPublicJWK()).toString();
        jwks = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwks.createContext("/jwks", ex -> {
            byte[] b = body.getBytes();
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        jwks.start();
        decoder = new JwtDecoderConfig().jwtDecoder(
                "http://127.0.0.1:" + jwks.getAddress().getPort() + "/jwks", ISSUER, "", "changeit");
    }

    @AfterEach
    void tearDown() { jwks.stop(0); }

    private String rs256(RSAKey key, String issuer, String type, long expiresInMs) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("user-1").issuer(issuer).claim("role", "ROLE_USER").claim("type", type)
                .issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis() + expiresInMs)).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    @Test
    void acceptsAValidAccessToken() throws Exception {
        Jwt jwt = decoder.decode(rs256(signingKey, ISSUER, "access", 60_000));
        assertEquals("user-1", jwt.getSubject());
        assertEquals("ROLE_USER", jwt.getClaimAsString("role"));
    }

    @Test
    void rejectsExpiredWrongIssuerAndNonAccessTokens() throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(rs256(signingKey, ISSUER, "access", -120_000)));
        assertThrows(JwtException.class, () -> decoder.decode(rs256(signingKey, "https://evil.test", "access", 60_000)));
        assertThrows(JwtException.class, () -> decoder.decode(rs256(signingKey, ISSUER, "refresh", 60_000)));
    }

    @Test
    void rejectsATokenSignedByAnyOtherKey() throws Exception {
        RSAKey attacker = new RSAKeyGenerator(2048).keyID("kid-1").generate(); // same kid, different key
        assertThrows(JwtException.class, () -> decoder.decode(rs256(attacker, ISSUER, "access", 60_000)));
    }

    @Test
    void rejectsHs256TokensEvenWhenKeyedWithThePublicKeyBytes() throws Exception {
        // Classic algorithm-confusion attack: use the (public) RSA key material as an HMAC secret.
        byte[] secret = signingKey.toPublicJWK().toRSAPublicKey().getEncoded();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("u").issuer(ISSUER).claim("type", "access")
                .expirationTime(new Date(System.currentTimeMillis() + 60_000)).build();
        SignedJWT forged = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("kid-1").build(), claims);
        forged.sign(new MACSigner(java.util.Arrays.copyOf(secret, 64)));
        assertThrows(JwtException.class, () -> decoder.decode(forged.serialize()));
    }

    @Test
    void rejectsAnUnsignedToken() {
        String none = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes())
                + "." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                  ("{\"sub\":\"u\",\"iss\":\"" + ISSUER + "\",\"type\":\"access\"}").getBytes()) + ".";
        assertThrows(JwtException.class, () -> decoder.decode(none));
    }
}
