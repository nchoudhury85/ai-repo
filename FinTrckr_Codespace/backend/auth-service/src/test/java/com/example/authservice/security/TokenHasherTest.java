package com.example.authservice.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TokenHasherTest {

    @Test
    void sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TokenHasher.sha256Hex("abc"));
    }

    @Test
    void rawTokensAreUrlSafeLongAndUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String t = TokenHasher.newRawToken();
            assertTrue(t.matches("[A-Za-z0-9_-]{43}"), t);   // 32 bytes, base64url, no padding
            assertTrue(seen.add(t));
        }
    }
}
