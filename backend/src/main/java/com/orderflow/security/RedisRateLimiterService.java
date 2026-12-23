package com.orderflow.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisRateLimiterService implements RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiterService.class);
    static final String KEY_PREFIX = "orderflow:ratelimit:";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<List> rateLimitScript;
    private final Clock clock;

    @Autowired
    public RedisRateLimiterService(StringRedisTemplate redisTemplate) {
        this(redisTemplate, Clock.systemUTC());
    }

    RedisRateLimiterService(StringRedisTemplate redisTemplate, Clock clock) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
        this.rateLimitScript = new DefaultRedisScript<>();
        this.rateLimitScript.setLocation(new ClassPathResource("redis/rate_limit.lua"));
        this.rateLimitScript.setResultType(List.class);
    }

    @Override
    public RateLimitResult consume(String bucketKey, int maxRequests, Duration window) {
        if (bucketKey == null || bucketKey.isBlank() || maxRequests <= 0 || window == null || window.isZero() || window.isNegative()) {
            return RateLimitResult.allow(Math.max(1, maxRequests), Math.max(0, maxRequests - 1));
        }

        String redisKey = KEY_PREFIX + bucketKey;
        long nowMs = clock.millis();
        long windowMs = window.toMillis();
        String member = nowMs + ":" + UUID.randomUUID();

        try {
            @SuppressWarnings("unchecked")
            List<Object> result = redisTemplate.execute(
                    rateLimitScript,
                    List.of(redisKey),
                    String.valueOf(windowMs),
                    String.valueOf(maxRequests),
                    String.valueOf(nowMs),
                    member
            );

            if (result == null || result.size() < 3) {
                log.warn("Unexpected Redis Lua rate-limit result for key '{}'; failing open", redisKey);
                return RateLimitResult.allow(maxRequests, maxRequests);
            }

            boolean allowed = toLong(result.get(0)) == 1L;
            int remaining = (int) Math.max(0L, toLong(result.get(1)));
            long retryAfterMs = toLong(result.get(2));
            long retryAfterSeconds = Math.max(1L, (retryAfterMs + 999L) / 1000L);

            return allowed
                    ? RateLimitResult.allow(maxRequests, remaining)
                    : RateLimitResult.deny(maxRequests, retryAfterSeconds);
        } catch (RuntimeException ex) {
            log.warn("Redis rate limiter failed for key '{}'; failing open: {}", redisKey, ex.getMessage());
            return RateLimitResult.allow(maxRequests, maxRequests);
        }
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
