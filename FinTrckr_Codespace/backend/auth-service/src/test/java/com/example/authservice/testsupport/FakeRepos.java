package com.example.authservice.testsupport;

import com.example.authservice.model.EmailVerificationToken;
import com.example.authservice.model.User;
import com.example.authservice.repository.EmailVerificationTokenRepository;
import com.example.authservice.repository.UserRepository;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.*;

/**
 * Tiny in-memory stand-ins for the Spring Data repositories, built with java.lang.reflect.Proxy
 * so tests need neither Mockito nor a database. Only the finder methods the services use are
 * implemented; anything else throws, so a test can't silently depend on an unmodelled call.
 */
public final class FakeRepos {

    private FakeRepos() {}

    public static final class Users {
        public final Map<String, User> byId = new LinkedHashMap<>();
        public final UserRepository repo;
        private int seq = 0;

        public Users() {
            InvocationHandler h = (proxy, m, a) -> switch (m.getName()) {
                case "save" -> {
                    User u = (User) a[0];
                    if (u.getId() == null) u.setId("user-" + (++seq));
                    byId.put(u.getId(), u);
                    yield u;
                }
                case "findById" -> Optional.ofNullable(byId.get((String) a[0]));
                case "findByEmail" -> byId.values().stream().filter(u -> u.getEmail().equals(a[0])).findFirst();
                case "findByProviderAndProviderId" -> byId.values().stream()
                        .filter(u -> u.getProvider() == a[0] && a[1].equals(u.getProviderId())).findFirst();
                case "existsByEmail" -> byId.values().stream().anyMatch(u -> u.getEmail().equals(a[0]));
                case "countByRole" -> byId.values().stream().filter(u -> u.getRole().equals(a[0])).count();
                case "toString" -> "FakeUsers";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == a[0];
                default -> throw new UnsupportedOperationException("FakeRepos.Users: " + m.getName());
            };
            this.repo = (UserRepository) Proxy.newProxyInstance(
                    UserRepository.class.getClassLoader(), new Class<?>[]{UserRepository.class}, h);
        }

        public User add(User u) { return repo.save(u); }
    }

    public static final class Tokens {
        public final Map<String, EmailVerificationToken> byId = new LinkedHashMap<>();
        public final EmailVerificationTokenRepository repo;
        private int seq = 0;

        public Tokens() {
            InvocationHandler h = (proxy, m, a) -> switch (m.getName()) {
                case "save" -> {
                    EmailVerificationToken t = (EmailVerificationToken) a[0];
                    if (t.getId() == null) t.setId("tok-" + (++seq));
                    byId.put(t.getId(), t);
                    yield t;
                }
                case "findByTokenHash" -> byId.values().stream().filter(t -> t.getTokenHash().equals(a[0])).findFirst();
                case "findFirstByUserIdOrderByCreatedAtDesc" -> byId.values().stream()
                        .filter(t -> t.getUserId().equals(a[0]))
                        .max(Comparator.comparing(EmailVerificationToken::getCreatedAt));
                case "toString" -> "FakeTokens";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == a[0];
                default -> throw new UnsupportedOperationException("FakeRepos.Tokens: " + m.getName());
            };
            this.repo = (EmailVerificationTokenRepository) Proxy.newProxyInstance(
                    EmailVerificationTokenRepository.class.getClassLoader(),
                    new Class<?>[]{EmailVerificationTokenRepository.class}, h);
        }
    }
}
