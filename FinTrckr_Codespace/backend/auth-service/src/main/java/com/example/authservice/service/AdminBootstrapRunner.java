package com.example.authservice.service;

import com.example.authservice.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** At startup, promotes already-verified accounts whose email is in ADMIN_BOOTSTRAP_EMAILS. */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminRoles adminRoles;
    private final UserRepository users;

    public AdminBootstrapRunner(AdminRoles adminRoles, UserRepository users) {
        this.adminRoles = adminRoles;
        this.users = users;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String email : adminRoles.bootstrapEmails()) {
            users.findByEmail(email)
                    .filter(u -> u.isEmailVerified() && !AdminRoles.ADMIN.equals(u.getRole()))
                    .ifPresent(u -> {
                        u.setRole(AdminRoles.ADMIN);
                        users.save(u);
                        log.warn("Bootstrap admin granted to userId={}", u.getId());
                    });
        }
    }
}
