package com.jobtracker.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimiterUnitTest {

    @Test
    void shouldEnforceWindowLimitAndResetAfterWindowExpires() {
        MutableClock clock = new MutableClock(1_000_000L);
        AuthRateLimiter limiter = new AuthRateLimiter(clock);

        assertThat(limiter.tryConsume("login", "1.1.1.1", 2, 60).allowed()).isTrue();
        assertThat(limiter.tryConsume("login", "1.1.1.1", 2, 60).allowed()).isTrue();

        AuthRateLimiter.RateLimitDecision blocked = limiter.tryConsume("login", "1.1.1.1", 2, 60);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isEqualTo(60L);

        clock.advanceMillis(30_000L);
        AuthRateLimiter.RateLimitDecision blockedMidWindow = limiter.tryConsume("login", "1.1.1.1", 2, 60);
        assertThat(blockedMidWindow.allowed()).isFalse();
        assertThat(blockedMidWindow.retryAfterSeconds()).isEqualTo(30L);

        clock.advanceMillis(30_000L);
        assertThat(limiter.tryConsume("login", "1.1.1.1", 2, 60).allowed()).isTrue();
    }

    @Test
    void shouldIsolateBucketsByEndpointAndClientIp() {
        MutableClock clock = new MutableClock(1_000_000L);
        AuthRateLimiter limiter = new AuthRateLimiter(clock);

        assertThat(limiter.tryConsume("login", "1.1.1.1", 1, 60).allowed()).isTrue();
        assertThat(limiter.tryConsume("login", "1.1.1.1", 1, 60).allowed()).isFalse();

        // Different endpoint for same IP remains allowed
        assertThat(limiter.tryConsume("register", "1.1.1.1", 1, 60).allowed()).isTrue();
        // Same endpoint for different IP remains allowed
        assertThat(limiter.tryConsume("login", "2.2.2.2", 1, 60).allowed()).isTrue();
    }

    private static final class MutableClock extends Clock {
        private final AtomicLong millis;

        private MutableClock(long initialMillis) {
            this.millis = new AtomicLong(initialMillis);
        }

        void advanceMillis(long delta) {
            millis.addAndGet(delta);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis.get());
        }

        @Override
        public long millis() {
            return millis.get();
        }
    }
}
