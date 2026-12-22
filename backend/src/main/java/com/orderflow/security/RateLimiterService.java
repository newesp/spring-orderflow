package com.orderflow.security;

import java.time.Duration;

public interface RateLimiterService {

    RateLimitResult consume(String bucketKey, int maxRequests, Duration window);

    record RateLimitResult(boolean allowed, int limit, int remaining, long retryAfterSeconds) {
        public static RateLimitResult allow(int limit, int remaining) {
            return new RateLimitResult(true, limit, Math.max(0, remaining), 0L);
        }

        public static RateLimitResult deny(int limit, long retryAfterSeconds) {
            return new RateLimitResult(false, limit, 0, Math.max(1L, retryAfterSeconds));
        }
    }
}
