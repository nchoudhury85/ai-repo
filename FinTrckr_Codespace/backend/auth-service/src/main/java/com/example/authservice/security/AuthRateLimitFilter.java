package com.example.authservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

// Fixed-window limiter, keyed by client IP + path. This closes an actual gap: there was
// previously NO rate limiting anywhere on login/register, which left both wide open to
// credential-stuffing and registration spam — the original design doc mentioned limiting
// "at the gateway," but no gateway was ever built, so nothing was enforcing it in practice.
//
// KNOWN LIMITATION: this state is per-instance and in-memory. It works for a single
// replica; running more than one auth-service instance needs a shared store (Redis +
// bucket4j is the standard upgrade) since each instance would otherwise count independently.
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LIMITED_PATHS = Set.of("/api/auth/login", "/api/auth/register",
            "/api/auth/verify-email", "/api/auth/resend-verification");
    private static final int MAX_REQUESTS_PER_WINDOW = 10;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, ConcurrentLinkedDeque<Instant>> hitsByKey = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (!LIMITED_PATHS.contains(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = clientIdentifier(request) + ":" + path;
        Instant now = Instant.now();
        Instant windowStart = now.minus(WINDOW);

        ConcurrentLinkedDeque<Instant> hits = hitsByKey.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());

        synchronized (hits) {
            while (!hits.isEmpty() && hits.peekFirst().isBefore(windowStart)) {
                hits.pollFirst();
            }

            if (hits.size() >= MAX_REQUESTS_PER_WINDOW) {
                response.setStatus(429); // 429 Too Many Requests
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Too many attempts. Please wait a minute and try again.\"}");
                return;
            }

            hits.addLast(now);
        }

        filterChain.doFilter(request, response);
    }

    private String clientIdentifier(HttpServletRequest request) {
        // X-Forwarded-For is only trustworthy behind a reverse proxy/load balancer that sets
        // it itself; in a direct-to-internet deployment without one, prefer request.getRemoteAddr().
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
