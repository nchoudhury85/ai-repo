package com.example.authservice.config;

import com.example.authservice.security.AuthRateLimitFilter;
import com.example.authservice.security.JwtAuthFilter;
import com.example.authservice.service.CustomOAuth2UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // powers @PreAuthorize("hasRole('ADMIN')") on AdminUserController
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final AuthRateLimitFilter authRateLimitFilter;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
    private final String allowedOrigin;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter,
                           AuthRateLimitFilter authRateLimitFilter,
                           CustomOAuth2UserService customOAuth2UserService,
                           OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler,
                           @Value("${app.cors.allowed-origin}") String allowedOrigin) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.authRateLimitFilter = authRateLimitFilter;
        this.customOAuth2UserService = customOAuth2UserService;
        this.oAuth2LoginSuccessHandler = oAuth2LoginSuccessHandler;
        this.allowedOrigin = allowedOrigin;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Work factor 12 — tune upward as hardware improves; never store plaintext passwords.
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        // Without this, Spring Security sends no CORS headers at all and browsers silently
        // block every cross-origin call from the React app — this was effectively unusable
        // from a browser until now. Locked to one explicit origin (not "*") because
        // allowCredentials(true) is required for the refresh_token cookie, and browsers
        // reject wildcard origins combined with credentials.
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(allowedOrigin));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // --- Encryption in transit ---
            .requiresChannel(channel -> channel.anyRequest().requiresSecure())
            .headers(headers -> headers
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(Duration.ofDays(365).getSeconds()))
            )

            .cors(cors -> {}) // picks up the CorsConfigurationSource bean above

            // The one cookie this service sets (refresh_token) is httpOnly + SameSite=Strict
            // and scoped to /api/auth, and it's never used to authorize arbitrary requests —
            // only /api/auth/refresh and /api/auth/logout read it, and SameSite=Strict already
            // stops it being sent on a cross-site request. CSRF tokens would protect a
            // session cookie used for general auth; that's not the shape of this API, so CSRF
            // protection stays off, same as before.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/api/auth/register", "/api/auth/login",
                        "/api/auth/refresh", "/api/auth/logout",
                        "/api/auth/verify-email", "/api/auth/resend-verification")
                    .permitAll()
                .requestMatchers("/.well-known/jwks.json").permitAll()
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                .anyRequest().authenticated()
            )

            // With oauth2Login configured, an unauthenticated API call would be answered with a 302
            // to Google instead of a 401, and the SPA's silent-refresh logic keys off 401.
            .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AntPathRequestMatcher("/api/**")))

            .oauth2Login(oauth2 -> oauth2
                .userInfoEndpoint(userInfo -> userInfo.userService(customOAuth2UserService))
                .successHandler(oAuth2LoginSuccessHandler)
            )

            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            // Runs before everything else so a flood of login/register attempts gets a 429
            // before it ever reaches password hashing or the database.
            .addFilterBefore(authRateLimitFilter, JwtAuthFilter.class);

        return http.build();
    }
}
