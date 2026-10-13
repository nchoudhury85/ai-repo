package com.example.transactionservice.security;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

/**
 * Builds an SSLContext that trusts ONLY the certificates in a PKCS12 truststore. Used so the
 * JWKS fetch can reach auth-service when it runs on a self-signed dev certificate, without
 * turning off certificate checking and without touching the JVM-wide default trust.
 */
public final class TruststoreSslContext {

    private TruststoreSslContext() {}

    public static SSLContext build(Path truststore, char[] password) {
        try (InputStream in = Files.newInputStream(truststore)) {
            KeyStore ks = KeyStore.getInstance("PKCS12");
            ks.load(in, password);
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx;
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException("Could not load JWKS truststore " + truststore, e);
        }
    }
}
