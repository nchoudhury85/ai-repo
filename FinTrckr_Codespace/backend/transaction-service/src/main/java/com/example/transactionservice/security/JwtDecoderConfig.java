package com.example.transactionservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import java.net.HttpURLConnection;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Verifies access tokens using auth-service's PUBLIC key, fetched from its JWKS endpoint.
 * This service holds no signing secret, so compromising it cannot forge tokens.
 */
@Configuration
public class JwtDecoderConfig {

    @Bean
    public JwtDecoder jwtDecoder(
            @Value("${app.jwt.jwks-uri}") String jwksUri,
            @Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.jwks-truststore-path:}") String truststorePath,
            @Value("${app.jwt.jwks-truststore-password:changeit}") String truststorePassword) {

        RestTemplate rest = new RestTemplate(requestFactory(truststorePath, truststorePassword));

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                // Pin the algorithm: a token claiming HS256 or "none" is rejected rather than
                // being verified with whatever key the header points at.
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .restOperations(rest)
                .build();

        // Default validators = signature-independent exp/nbf checks, plus exact issuer match.
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<Jwt>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new AccessTokenTypeValidator()));
        return decoder;
    }

    private static SimpleClientHttpRequestFactory requestFactory(String truststorePath, String password) {
        final SSLContext ssl = truststorePath.isBlank()
                ? null
                : TruststoreSslContext.build(Path.of(truststorePath), password.toCharArray());

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory() {
            @Override
            protected void prepareConnection(HttpURLConnection connection, String httpMethod) throws java.io.IOException {
                super.prepareConnection(connection, httpMethod);
                if (ssl != null && connection instanceof HttpsURLConnection https) {
                    https.setSSLSocketFactory(ssl.getSocketFactory());
                }
            }
        };
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(3).toMillis());
        return factory;
    }
}
