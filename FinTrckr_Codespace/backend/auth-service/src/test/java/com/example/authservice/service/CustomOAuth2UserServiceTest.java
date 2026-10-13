package com.example.authservice.service;

import com.example.authservice.event.UserEventPublisher;
import com.example.authservice.event.UserRegisteredEvent;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.testsupport.FakeRepos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustomOAuth2UserServiceTest {

    FakeRepos.Users users;
    List<UserRegisteredEvent> events;
    CustomOAuth2UserService service;

    @BeforeEach
    void setUp() {
        users = new FakeRepos.Users();
        events = new ArrayList<>();
        UserEventPublisher publisher = new UserEventPublisher(null, "t") {
            @Override public void publishUserRegistered(UserRegisteredEvent e) { events.add(e); }
        };
        service = new CustomOAuth2UserService(users.repo, publisher, new AdminRoles("boss@example.com"));
    }

    @Test
    void newGoogleUserIsVerifiedAndAnnounced() {
        User u = service.provisionGoogleUser("g-1", "new@example.com", "New");
        assertTrue(u.isEmailVerified());
        assertEquals("ROLE_USER", u.getRole());
        assertEquals(1, events.size());
    }

    @Test
    void bootstrapAdminEmailGetsAdminViaGoogle() {
        assertEquals("ROLE_ADMIN", service.provisionGoogleUser("g-2", "boss@example.com", "Boss").getRole());
    }

    @Test
    void linkingAnUNVERIFIEDLocalAccountDropsItsPassword() {
        // Attacker pre-registers the victim's address with a password they know...
        users.add(User.builder().email("victim@example.com").passwordHash("attacker-chosen-hash")
                .provider(AuthProvider.LOCAL).emailVerified(false).build());
        // ...then the real owner signs in with Google.
        User linked = service.provisionGoogleUser("g-3", "victim@example.com", "Victim");

        assertNull(linked.getPasswordHash(), "attacker's password must not survive the link");
        assertTrue(linked.isEmailVerified());
        assertEquals(AuthProvider.GOOGLE, linked.getProvider());
        assertTrue(events.isEmpty(), "linking is not a new registration");
    }

    @Test
    void linkingAVERIFIEDLocalAccountKeepsItsPassword() {
        users.add(User.builder().email("real@example.com").passwordHash("owner-hash")
                .provider(AuthProvider.LOCAL).emailVerified(true).build());
        User linked = service.provisionGoogleUser("g-4", "real@example.com", "Real");
        assertEquals("owner-hash", linked.getPasswordHash());
    }

    @Test
    void returningGoogleUserIsFoundNotDuplicated() {
        service.provisionGoogleUser("g-5", "again@example.com", "A");
        service.provisionGoogleUser("g-5", "again@example.com", "A");
        assertEquals(1, users.byId.size());
        assertEquals(1, events.size());
    }
}
