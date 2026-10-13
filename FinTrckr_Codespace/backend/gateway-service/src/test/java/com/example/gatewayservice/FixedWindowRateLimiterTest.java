package com.example.gatewayservice;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class FixedWindowRateLimiterTest {

    static final class TestClock extends Clock {
        long ms = 1_000_000;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(ms); }
        @Override public long millis() { return ms; }
    }

    @Test
    void allowsUpToTheLimitThenBlocks() {
        TestClock c = new TestClock();
        var l = new FixedWindowRateLimiter(3, Duration.ofMinutes(1), c);
        assertTrue(l.tryAcquire("ip"));
        assertTrue(l.tryAcquire("ip"));
        assertTrue(l.tryAcquire("ip"));
        assertFalse(l.tryAcquire("ip"));
    }

    @Test
    void keysAreIndependent() {
        var l = new FixedWindowRateLimiter(1, Duration.ofMinutes(1), new TestClock());
        assertTrue(l.tryAcquire("a"));
        assertTrue(l.tryAcquire("b"));
        assertFalse(l.tryAcquire("a"));
    }

    @Test
    void windowSlidesSoOldHitsStopCounting() {
        TestClock c = new TestClock();
        var l = new FixedWindowRateLimiter(2, Duration.ofMinutes(1), c);
        assertTrue(l.tryAcquire("ip"));            // t=0
        c.ms += 30_000;
        assertTrue(l.tryAcquire("ip"));            // t=30s
        assertFalse(l.tryAcquire("ip"));
        c.ms += 30_001;                            // t=60.001s: first hit has aged out
        assertTrue(l.tryAcquire("ip"));
        assertFalse(l.tryAcquire("ip"));
    }

    @Test
    void blockedAttemptsDoNotExtendTheLockout() {
        TestClock c = new TestClock();
        var l = new FixedWindowRateLimiter(1, Duration.ofMinutes(1), c);
        assertTrue(l.tryAcquire("ip"));
        for (int i = 0; i < 50; i++) { c.ms += 1000; if (i < 59) assertFalse(l.tryAcquire("ip")); }
        c.ms += 10_000;                            // > 60s since the one counted hit
        assertTrue(l.tryAcquire("ip"));
    }

    @Test
    void evictIdleDropsStaleKeysWithoutBreakingLiveOnes() {
        TestClock c = new TestClock();
        var l = new FixedWindowRateLimiter(1, Duration.ofMinutes(1), c);
        assertTrue(l.tryAcquire("old"));
        c.ms += 120_000;
        assertTrue(l.tryAcquire("live"));
        l.evictIdle();
        assertTrue(l.tryAcquire("old"));           // evicted -> fresh
        assertFalse(l.tryAcquire("live"));         // still tracked
    }
}
