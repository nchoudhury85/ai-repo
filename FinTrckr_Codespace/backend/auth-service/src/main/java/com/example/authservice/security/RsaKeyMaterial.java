package com.example.authservice.security;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The auth service's RSA signing key pair, derived from a single PKCS#8 private key.
 *
 * <p>Deliberately plain JDK (no Spring, no JJWT) so it can be unit-tested in isolation. The
 * public half is derived from the private CRT key, so there is only ever one secret to
 * configure and the two halves can never mismatch.
 */
public final class RsaKeyMaterial {

    /** RFC 7518 §3.3: RS256 keys must be at least 2048 bits. */
    static final int MIN_MODULUS_BITS = 2048;

    private final RSAPrivateCrtKey privateKey;
    private final RSAPublicKey publicKey;
    private final String keyId;

    private RsaKeyMaterial(RSAPrivateCrtKey privateKey, RSAPublicKey publicKey) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.keyId = thumbprint(publicKey);
    }

    public static RsaKeyMaterial fromPkcs8Pem(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalArgumentException("RSA private key is empty");
        }
        if (pem.contains("BEGIN RSA PRIVATE KEY")) {
            throw new IllegalArgumentException(
                    "Key is PKCS#1 ('BEGIN RSA PRIVATE KEY'); convert it to PKCS#8 "
                            + "('BEGIN PRIVATE KEY') — see scripts/generate-jwt-keys.sh");
        }
        String body = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(body);
            PrivateKey parsed = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
            if (!(parsed instanceof RSAPrivateCrtKey crt)) {
                throw new IllegalArgumentException("RSA private key lacks CRT parameters; cannot derive public key");
            }
            if (crt.getModulus().bitLength() < MIN_MODULUS_BITS) {
                throw new IllegalArgumentException(
                        "RSA key is " + crt.getModulus().bitLength() + " bits; RS256 requires at least "
                                + MIN_MODULUS_BITS);
            }
            RSAPublicKey pub = (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
            return new RsaKeyMaterial(crt, pub);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Could not parse RSA private key (expected unencrypted PKCS#8 PEM)", e);
        }
    }

    public PrivateKey privateKey() { return privateKey; }

    public PublicKey publicKey() { return publicKey; }

    public String keyId() { return keyId; }

    /** The JWKS document (RFC 7517) containing only the PUBLIC key. */
    public Map<String, Object> publicJwks() {
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        jwk.put("use", "sig");
        jwk.put("alg", "RS256");
        jwk.put("kid", keyId);
        jwk.put("n", b64url(unsignedBytes(publicKey.getModulus())));
        jwk.put("e", b64url(unsignedBytes(publicKey.getPublicExponent())));
        return Map.of("keys", List.of(jwk));
    }

    /** RFC 7638 JWK thumbprint: SHA-256 over the canonical {"e","kty","n"} JSON, base64url. */
    public static String thumbprint(RSAPublicKey key) {
        String canonical = "{\"e\":\"" + b64url(unsignedBytes(key.getPublicExponent()))
                + "\",\"kty\":\"RSA\",\"n\":\"" + b64url(unsignedBytes(key.getModulus())) + "\"}";
        try {
            return b64url(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Big-endian magnitude without BigInteger's leading sign byte, as JWK requires. */
    static byte[] unsignedBytes(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] trimmed = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, trimmed, 0, trimmed.length);
            return trimmed;
        }
        return bytes;
    }

    private static String b64url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
