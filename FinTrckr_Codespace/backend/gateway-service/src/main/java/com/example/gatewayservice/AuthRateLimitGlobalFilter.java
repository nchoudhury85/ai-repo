package com.example.gatewayservice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;

/**
 * Rate-limits the unauthenticated credential endpoints at the edge, keyed by the TCP peer
 * address — never by X-Forwarded-For, which a client can set to anything to dodge the limit.
 */
@Component
@EnableScheduling
public class AuthRateLimitGlobalFilter implements GlobalFilter, Ordered {

    static final Set<String> LIMITED = Set.of(
            "/api/auth/login", "/api/auth/register",
            "/api/auth/verify-email", "/api/auth/resend-verification");

    private final FixedWindowRateLimiter limiter;

    public AuthRateLimitGlobalFilter(@Value("${gateway.rate-limit.auth-per-minute:10}") int perMinute) {
        this.limiter = new FixedWindowRateLimiter(perMinute, Duration.ofMinutes(1), Clock.systemUTC());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (!LIMITED.contains(path)) {
            return chain.filter(exchange);
        }
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        String ip = remote == null || remote.getAddress() == null ? "unknown" : remote.getAddress().getHostAddress();
        if (limiter.tryAcquire(ip + ":" + path)) {
            return chain.filter(exchange);
        }
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = "{\"message\":\"Too many attempts. Please wait a minute and try again.\"}".getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    @Scheduled(fixedDelay = 300_000)
    void evict() {
        limiter.evictIdle();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
