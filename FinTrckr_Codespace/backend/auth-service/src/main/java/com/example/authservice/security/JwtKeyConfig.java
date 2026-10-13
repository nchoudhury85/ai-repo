package com.example.authservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads the signing key once at startup. Source order: a PEM file path (preferred — mount it
 * as a secret), then an inline PEM env var. With neither set, startup fails loudly rather
 * than generating a throwaway key that would silently invalidate every token on restart.
 */
@Configuration
public class JwtKeyConfig {

    @Bean
    public RsaKeyMaterial rsaKeyMaterial(
            @Value("${app.jwt.private-key-path:}") String path,
            @Value("${app.jwt.private-key:}") String inlinePem) throws IOException {
        if (!path.isBlank()) {
            return RsaKeyMaterial.fromPkcs8Pem(Files.readString(Path.of(path)));
        }
        if (!inlinePem.isBlank()) {
            return RsaKeyMaterial.fromPkcs8Pem(inlinePem.replace("\\n", "\n"));
        }
        throw new IllegalStateException(
                "No JWT signing key configured. Set JWT_PRIVATE_KEY_PATH (or JWT_PRIVATE_KEY); "
                        + "generate one with scripts/generate-jwt-keys.sh");
    }
}
