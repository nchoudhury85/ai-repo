package com.example.gatewayservice;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-log limiter: at most {@code maxRequests} per {@code window} per key. Plain JDK so it
 * can be unit-tested without Spring. State is per-process (see README for the Redis upgrade
 * needed once more than one gateway instance runs).
 */
public class FixedWindowRateLimiter {

    private final int maxRequests;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int maxRequests, Duration window, Clock clock) {
        this.maxRequests = maxRequests;
        this.window = window;
        this.clock = clock;
    }

    /** @return true if the request is allowed (and counted), false if the key is over its limit. */
    public boolean tryAcquire(String key) {
        long now = clock.millis();
        long cutoff = now - window.toMillis();
        Deque<Long> deque = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxRequests) {
                return false;
            }
            deque.addLast(now);
            return true;
        }
    }

    /** Drops idle keys so the map can't grow without bound. Call periodically. */
    public void evictIdle() {
        long cutoff = clock.millis() - window.toMillis();
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Long last = e.getValue().peekLast();
                return last == null || last <= cutoff;
            }
        });
    }
}
