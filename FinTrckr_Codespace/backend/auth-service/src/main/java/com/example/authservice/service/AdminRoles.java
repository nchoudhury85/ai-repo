package com.example.authservice.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Break-glass first-admin mechanism: addresses listed in ADMIN_BOOTSTRAP_EMAILS become admins
 * once their email is VERIFIED (by link or by Google). Tying it to verification matters —
 * otherwise anyone could register an admin's address first and inherit the role.
 */
@Component
public class AdminRoles {

    public static final String ADMIN = "ROLE_ADMIN";
    public static final String USER = "ROLE_USER";

    private final Set<String> bootstrapEmails;

    public AdminRoles(@Value("${app.admin.bootstrap-emails:}") String csv) {
        this.bootstrapEmails = parse(csv);
    }

    static Set<String> parse(String csv) {
        if (csv == null || csv.isBlank()) return Set.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isBootstrapAdmin(String email) {
        return email != null && bootstrapEmails.contains(email.trim().toLowerCase(Locale.ROOT));
    }

    public Set<String> bootstrapEmails() {
        return bootstrapEmails;
    }
}
