package com.orderflow.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
public class NoOpRateLimiterService implements RateLimiterService {

    @Override
    public RateLimitResult consume(String bucketKey, int maxRequests, Duration window) {
        return RateLimitResult.allow(maxRequests, maxRequests);
    }
}
