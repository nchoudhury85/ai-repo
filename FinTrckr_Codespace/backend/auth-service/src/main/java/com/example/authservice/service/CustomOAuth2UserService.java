package com.example.authservice.service;

import com.example.authservice.event.UserEventPublisher;
import com.example.authservice.event.UserRegisteredEvent;
import com.example.authservice.model.AuthProvider;
import com.example.authservice.model.User;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.service.AdminRoles;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final UserRepository userRepository;
    private final UserEventPublisher userEventPublisher;
    private final AdminRoles adminRoles;

    public CustomOAuth2UserService(UserRepository userRepository, UserEventPublisher userEventPublisher,
                                   AdminRoles adminRoles) {
        this.userRepository = userRepository;
        this.userEventPublisher = userEventPublisher;
        this.adminRoles = adminRoles;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(request);

        String providerId = oAuth2User.getAttribute("sub");
        String email = oAuth2User.getAttribute("email");
        String name = oAuth2User.getAttribute("name");

        if (email == null || providerId == null) {
            throw new OAuth2AuthenticationException("Google account did not return email/sub claim");
        }

        // Only trust an address Google itself says it verified; otherwise we could link or
        // create an account for an email the person doesn't control.
        if (!Boolean.TRUE.equals(oAuth2User.getAttribute("email_verified"))) {
            throw new OAuth2AuthenticationException("Google account email is not verified");
        }

        provisionGoogleUser(providerId, email.trim().toLowerCase(), name);

        return oAuth2User;
    }

    /** Finds, links or creates the local account for a Google identity. Split out of loadUser
     *  so the account-linking rules can be tested without calling Google. */
    User provisionGoogleUser(String providerId, String email, String name) {
        return userRepository.findByProviderAndProviderId(AuthProvider.GOOGLE, providerId)
                .orElseGet(() -> {
                    // If a local-password account already exists with this email, link it
                    // instead of creating a duplicate — same person, second login method.
                    // Linking isn't a new registration, so only the brand-new-user branch below
                    // publishes user.registered.
                    Optional<User> existingByEmail = userRepository.findByEmail(email);

                    if (existingByEmail.isPresent()) {
                        User existing = existingByEmail.get();
                        // Pre-hijacking defence: if the local account was never verified, whoever
                        // created it chose its password and may not be this person. Drop that
                        // password so it can't be used to log into the now-verified account.
                        if (!existing.isEmailVerified()) {
                            existing.setPasswordHash(null);
                        }
                        existing.setEmailVerified(true);
                        if (adminRoles.isBootstrapAdmin(existing.getEmail())) {
                            existing.setRole(AdminRoles.ADMIN);
                        }
                        existing.setProvider(AuthProvider.GOOGLE);
                        existing.setProviderId(providerId);
                        return userRepository.save(existing);
                    }

                    User newUser = userRepository.save(User.builder()
                            .email(email)
                            .name(name)
                            .provider(AuthProvider.GOOGLE)
                            .providerId(providerId)
                            .emailVerified(true)
                            .role(adminRoles.isBootstrapAdmin(email) ? AdminRoles.ADMIN : AdminRoles.USER)
                            .build());

                    userEventPublisher.publishUserRegistered(
                            new UserRegisteredEvent(newUser.getId(), newUser.getEmail(), newUser.getName(), Instant.now()));

                    return newUser;
                });
    }
}
