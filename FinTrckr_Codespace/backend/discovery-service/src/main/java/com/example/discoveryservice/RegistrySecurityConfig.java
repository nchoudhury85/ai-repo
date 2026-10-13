package com.example.discoveryservice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Everything on the registry needs authentication — otherwise any process that can reach it
 * could register itself under "auth-service" and have the gateway send it real login traffic.
 * There is deliberately no default password: startup fails if EUREKA_PASSWORD is missing.
 */
@Configuration
public class RegistrySecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public InMemoryUserDetailsManager users(
            @Value("${registry.user}") String user,
            @Value("${registry.password}") String password,
            PasswordEncoder encoder) {
        if (password == null || password.length() < 16) {
            throw new IllegalStateException("EUREKA_PASSWORD must be set and at least 16 characters");
        }
        UserDetails u = User.withUsername(user).password(encoder.encode(password)).roles("SERVICE").build();
        return new InMemoryUserDetailsManager(u);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Eureka clients POST/PUT/DELETE registrations without CSRF tokens.
            .csrf(csrf -> csrf.ignoringRequestMatchers("/eureka/**"))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health").permitAll()
                .anyRequest().hasRole("SERVICE"))
            .httpBasic(Customizer.withDefaults());
        return http.build();
    }
}
