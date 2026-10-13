package com.example.authservice.service;

import com.example.authservice.exception.AdminOperationException;
import com.example.authservice.model.User;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.security.RefreshTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository users;
    private final RefreshTokenService refreshTokens;

    public AdminUserService(UserRepository users, RefreshTokenService refreshTokens) {
        this.users = users;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return users.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new AdminOperationException("User not found.", true));
    }

    /**
     * Promotes or demotes a user. Guards: you cannot change your own role (so an admin can't
     * accidentally lock everyone out), the target must exist and have a verified email, and the
     * last remaining admin can never be demoted. All sessions of the target are revoked so a
     * demoted admin can't keep refreshing into admin-level tokens (an access token already
     * issued stays valid until it expires, at most 15 minutes).
     */
    @Transactional
    public User changeRole(String actingAdminId, String targetUserId, String newRole) {
        if (actingAdminId.equals(targetUserId)) {
            throw new AdminOperationException("You cannot change your own role.", false);
        }
        User target = users.findById(targetUserId)
                .orElseThrow(() -> new AdminOperationException("User not found.", true));

        if (target.getRole().equals(newRole)) {
            return target; // no-op
        }
        if (AdminRoles.ADMIN.equals(newRole) && !target.isEmailVerified()) {
            throw new AdminOperationException("Cannot promote a user whose email is not verified.", false);
        }
        if (AdminRoles.ADMIN.equals(target.getRole()) && AdminRoles.USER.equals(newRole)
                && users.countByRole(AdminRoles.ADMIN) <= 1) {
            throw new AdminOperationException("Cannot demote the last remaining admin.", false);
        }

        String oldRole = target.getRole();
        target.setRole(newRole);
        users.save(target);
        refreshTokens.revokeAllForUser(target.getId());
        log.warn("AUDIT role change: actor={} target={} {} -> {}", actingAdminId, targetUserId, oldRole, newRole);
        return target;
    }
}
