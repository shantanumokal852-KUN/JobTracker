package com.jobtracker.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory fixed-window rate limiter keyed by endpoint and client IP.
 * Note: State is local to a single JVM instance and is not shared across multiple replicas.
 */
@Component
public class AuthRateLimiter {

    private static final int CLEANUP_THRESHOLD = 1000;
    private static final int CLEANUP_INTERVAL = 100;

    private final Clock clock;
    private final ConcurrentHashMap<String, WindowBucket> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger operations = new AtomicInteger(0);

    @Autowired
    public AuthRateLimiter() {
        this(Clock.systemUTC());
    }

    public AuthRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public RateLimitDecision tryConsume(String endpointKey, String clientIp, int maxRequests, long windowSeconds) {
        long nowMillis = clock.millis();
        long windowMillis = Math.max(1L, windowSeconds) * 1000L;
        String bucketKey = endpointKey + ":" + clientIp;

        if (operations.incrementAndGet() % CLEANUP_INTERVAL == 0 && buckets.size() >= CLEANUP_THRESHOLD) {
            evictExpired(nowMillis, windowMillis);
        }

        WindowBucket bucket = buckets.computeIfAbsent(bucketKey, k -> new WindowBucket(nowMillis));
        synchronized (bucket) {
            long elapsed = nowMillis - bucket.windowStartMillis;
            if (elapsed >= windowMillis) {
                bucket.windowStartMillis = nowMillis;
                bucket.count = 1;
                return new RateLimitDecision(true, Math.max(0, maxRequests - 1), 0L);
            }

            if (bucket.count < maxRequests) {
                bucket.count++;
                return new RateLimitDecision(true, Math.max(0, maxRequests - bucket.count), 0L);
            }

            long remainingMillis = Math.max(1L, windowMillis - elapsed);
            long retryAfterSeconds = (remainingMillis + 999L) / 1000L;
            return new RateLimitDecision(false, 0, retryAfterSeconds);
        }
    }

    private void evictExpired(long nowMillis, long windowMillis) {
        buckets.entrySet().removeIf(entry -> {
            WindowBucket b = entry.getValue();
            synchronized (b) {
                return (nowMillis - b.windowStartMillis) >= windowMillis;
            }
        });
    }

    public record RateLimitDecision(boolean allowed, int remaining, long retryAfterSeconds) {
    }

    private static final class WindowBucket {
        private long windowStartMillis;
        private int count;

        private WindowBucket(long windowStartMillis) {
            this.windowStartMillis = windowStartMillis;
            this.count = 0;
        }
    }
}
