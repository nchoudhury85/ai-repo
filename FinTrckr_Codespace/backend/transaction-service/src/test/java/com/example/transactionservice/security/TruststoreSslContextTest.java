package com.example.transactionservice.security;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.Test;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.file.Path;
import java.security.KeyStore;

import static org.junit.jupiter.api.Assertions.*;

class TruststoreSslContextTest {

    private static final char[] PW = "changeit".toCharArray();

    private static Path res(String name) throws Exception {
        return Path.of(TruststoreSslContextTest.class.getResource("/certs/" + name).toURI());
    }

    private static HttpsServer startServer() throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (var in = java.nio.file.Files.newInputStream(res("test-server.p12"))) { ks.load(in, PW); }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, PW);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        HttpsServer server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(ctx));
        server.createContext("/jwks", ex -> {
            byte[] body = "{\"keys\":[]}".getBytes();
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        return server;
    }

    private static int get(HttpsServer server, String truststore) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(
                "https://localhost:" + server.getAddress().getPort() + "/jwks").openConnection();
        c.setSSLSocketFactory(TruststoreSslContext.build(res(truststore), PW).getSocketFactory());
        return c.getResponseCode();
    }

    @Test
    void trustsOnlyTheCertificateInTheTruststore() throws Exception {
        HttpsServer server = startServer();
        try {
            assertEquals(200, get(server, "test-trust.p12"));
            assertThrows(SSLHandshakeException.class, () -> get(server, "test-wrong-trust.p12"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void missingTruststoreFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> TruststoreSslContext.build(Path.of("does-not-exist.p12"), PW));
    }
}
