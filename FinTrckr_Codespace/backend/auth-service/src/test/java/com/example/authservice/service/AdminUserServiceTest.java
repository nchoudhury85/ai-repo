package com.example.authservice.service;

import com.example.authservice.exception.AdminOperationException;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.security.RefreshTokenService;
import com.example.authservice.testsupport.FakeRepos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdminUserServiceTest {

    FakeRepos.Users users;
    List<String> revoked;
    AdminUserService service;
    User admin, otherAdmin, member, unverified;

    @BeforeEach
    void setUp() {
        users = new FakeRepos.Users();
        revoked = new ArrayList<>();
        RefreshTokenService refresh = new RefreshTokenService(null, 0) {
            @Override public void revokeAllForUser(String userId) { revoked.add(userId); }
        };
        service = new AdminUserService(users.repo, refresh);
        admin = users.add(User.builder().email("admin@x.io").provider(AuthProvider.LOCAL).emailVerified(true).role("ROLE_ADMIN").build());
        member = users.add(User.builder().email("m@x.io").provider(AuthProvider.LOCAL).emailVerified(true).build());
        unverified = users.add(User.builder().email("u@x.io").provider(AuthProvider.LOCAL).emailVerified(false).build());
    }

    @Test
    void promotesVerifiedUserAndEndsTheirSessions() {
        service.changeRole(admin.getId(), member.getId(), "ROLE_ADMIN");
        assertEquals("ROLE_ADMIN", users.byId.get(member.getId()).getRole());
        assertEquals(List.of(member.getId()), revoked);
    }

    @Test
    void refusesToPromoteAnUnverifiedUser() {
        var ex = assertThrows(AdminOperationException.class,
                () -> service.changeRole(admin.getId(), unverified.getId(), "ROLE_ADMIN"));
        assertFalse(ex.isNotFound());
        assertEquals("ROLE_USER", users.byId.get(unverified.getId()).getRole());
        assertTrue(revoked.isEmpty());
    }

    @Test
    void cannotChangeYourOwnRole() {
        assertThrows(AdminOperationException.class,
                () -> service.changeRole(admin.getId(), admin.getId(), "ROLE_USER"));
        assertEquals("ROLE_ADMIN", users.byId.get(admin.getId()).getRole());
    }

    @Test
    void cannotDemoteTheLastAdmin() {
        // The acting admin is a different account; make it a non-admin-count scenario:
        // only `target` is an admin, and the actor is some other id (e.g. a stale token).
        var ex = assertThrows(AdminOperationException.class,
                () -> service.changeRole("some-other-actor", admin.getId(), "ROLE_USER"));
        assertTrue(ex.getMessage().contains("last remaining admin"));
        assertEquals("ROLE_ADMIN", users.byId.get(admin.getId()).getRole());
    }

    @Test
    void canDemoteAnAdminWhenAnotherAdminExists() {
        otherAdmin = users.add(User.builder().email("a2@x.io").provider(AuthProvider.LOCAL).emailVerified(true).role("ROLE_ADMIN").build());
        service.changeRole(otherAdmin.getId(), admin.getId(), "ROLE_USER");
        assertEquals("ROLE_USER", users.byId.get(admin.getId()).getRole());
        assertEquals(List.of(admin.getId()), revoked);
    }

    @Test
    void unknownTargetIsNotFoundAndNoOpChangesNothing() {
        var ex = assertThrows(AdminOperationException.class,
                () -> service.changeRole(admin.getId(), "ghost", "ROLE_ADMIN"));
        assertTrue(ex.isNotFound());
        service.changeRole(admin.getId(), member.getId(), "ROLE_USER"); // already USER
        assertTrue(revoked.isEmpty(), "a no-op must not sign anyone out");
    }
}
