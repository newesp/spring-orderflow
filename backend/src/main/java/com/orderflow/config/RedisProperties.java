package com.orderflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.redis")
public record RedisProperties(
        boolean enabled,
        long dashboardCacheTtlSeconds,
        RateLimit rateLimit
) {
    public record RateLimit(int loginMaxRequests, long loginWindowSeconds) {
        public int resolvedLoginMaxRequests() {
            return loginMaxRequests > 0 ? loginMaxRequests : 10;
        }

        public long resolvedLoginWindowSeconds() {
            return loginWindowSeconds > 0 ? loginWindowSeconds : 60L;
        }
    }

    public long resolvedDashboardCacheTtlSeconds() {
        return dashboardCacheTtlSeconds > 0 ? dashboardCacheTtlSeconds : 60L;
    }

    public RateLimit resolvedRateLimit() {
        return rateLimit != null ? rateLimit : new RateLimit(10, 60L);
    }
}
