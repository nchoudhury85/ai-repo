package com.example.authservice.security;

import org.junit.jupiter.api.Test;

import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsaKeyMaterialTest {

    private static String pem(int bits) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(bits);
        String b64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(g.generateKeyPair().getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----\n";
    }

    @Test
    void publicKeyIsDerivedAndVerifiesPrivateKeySignatures() throws Exception {
        RsaKeyMaterial k = RsaKeyMaterial.fromPkcs8Pem(pem(2048));
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(k.privateKey());
        s.update("hello".getBytes());
        byte[] sig = s.sign();
        Signature v = Signature.getInstance("SHA256withRSA");
        v.initVerify(k.publicKey());
        v.update("hello".getBytes());
        assertTrue(v.verify(sig));
    }

    @Test
    @SuppressWarnings("unchecked")
    void jwksContainsOnlyPublicMembers() throws Exception {
        RsaKeyMaterial k = RsaKeyMaterial.fromPkcs8Pem(pem(2048));
        Map<String, Object> jwk = ((List<Map<String, Object>>) k.publicJwks().get("keys")).get(0);
        assertEquals("RSA", jwk.get("kty"));
        assertEquals("RS256", jwk.get("alg"));
        assertEquals(k.keyId(), jwk.get("kid"));
        assertEquals("AQAB", jwk.get("e"));
        for (String secret : List.of("d", "p", "q", "dp", "dq", "qi")) {
            assertFalse(jwk.containsKey(secret), "private member leaked: " + secret);
        }
    }

    @Test
    void thumbprintMatchesRfc7638Example() {
        // RFC 7638 §3.1 example key; expected thumbprint from the RFC.
        var n = new java.math.BigInteger(1, Base64.getUrlDecoder().decode(
                "0vx7agoebGcQSuuPiLJXZptN9nndrQmbXEps2aiAFbWhM78LhWx4cbbfAAtVT86zwu1RK7aPFFxuhDR1L6tSoc_BJECPebWKRXjBZCiFV4n3oknjhMstn64tZ_2W-5JsGY4Hc5n9yBXArwl93lqt7_RN5w6Cf0h4QyQ5v-65YGjQR0_FDW2QvzqY368QQMicAtaSqzs8KJZgnYb9c7d0zgdAZHzu6qMQvRL5hajrn1n91CbOpbISD08qNLyrdkt-bFTWhAI4vMQFh6WeZu0fM4lFd2NcRwr3XPksINHaQ-G_xBniIqbw0Ls1jF44-csFCur-kEgU8awapJzKnqDKgw"));
        var key = (java.security.interfaces.RSAPublicKey) assertDoesNotThrow(() ->
                java.security.KeyFactory.getInstance("RSA").generatePublic(
                        new java.security.spec.RSAPublicKeySpec(n, java.math.BigInteger.valueOf(65537))));
        // RFC 7638's example uses e=AQAB (65537); its published thumbprint is below.
        assertEquals("NzbLsXh8uDCcd-6MNwXF4W_7noWXFZAfHkxZsRGC9Xs", RsaKeyMaterial.thumbprint(key));
    }

    @Test
    void rejectsKeysBelow2048Bits() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> RsaKeyMaterial.fromPkcs8Pem(pem(1024)));
    }

    @Test
    void rejectsPkcs1AndGarbageAndBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> RsaKeyMaterial.fromPkcs8Pem("-----BEGIN RSA PRIVATE KEY-----\nabc\n-----END RSA PRIVATE KEY-----"));
        assertThrows(IllegalArgumentException.class, () -> RsaKeyMaterial.fromPkcs8Pem("garbage"));
        assertThrows(IllegalArgumentException.class, () -> RsaKeyMaterial.fromPkcs8Pem(" "));
    }
}
