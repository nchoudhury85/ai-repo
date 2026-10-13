package com.example.transactionservice.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.*;

class AccessTokenTypeValidatorTest {

    private static Jwt jwt(String type) {
        Jwt.Builder b = Jwt.withTokenValue("t").header("alg", "RS256").subject("u1");
        if (type != null) b.claim("type", type);
        return b.build();
    }

    @Test
    void acceptsAccessTokens() {
        assertFalse(new AccessTokenTypeValidator().validate(jwt("access")).hasErrors());
    }

    @Test
    void rejectsAnyOtherOrMissingType() {
        assertTrue(new AccessTokenTypeValidator().validate(jwt("refresh")).hasErrors());
        assertTrue(new AccessTokenTypeValidator().validate(jwt(null)).hasErrors());
    }
}
