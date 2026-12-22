package com.orderflow.security;

import com.orderflow.config.CacheNames;
import com.orderflow.config.RedisConfig;
import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.dashboard.DashboardMetricsResponse;
import com.orderflow.dto.order.OrderItemResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.service.DashboardCacheInvalidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisCacheAndSecurityUnitTest {

    @AfterEach
    void cleanupTxSync() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void dashboardMetricsRoundTripsCleanlyThroughJacksonRedisSerializer() {
        Jackson2JsonRedisSerializer<DashboardMetricsResponse> serializer = RedisConfig.dashboardMetricsSerializer();
        OffsetDateTime timestamp = OffsetDateTime.of(2026, 12, 22, 10, 30, 0, 0, ZoneOffset.UTC);

        OrderItemResponse item = new OrderItemResponse(1L, UUID.randomUUID(), "職人手沖濾杯咖啡禮盒", 1680, 2, 3360);
        OrderResponse order = new OrderResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "陳志明",
                "customer001@example.com",
                OrderStatus.PROCESSING,
                OrderStatus.PROCESSING.allowedNextStatusValues(),
                3360,
                timestamp,
                timestamp,
                List.of(item)
        );
        DashboardMetricsResponse original = new DashboardMetricsResponse(
                20L, 18L, 200L, 10000L,
                1500L, 2000L, 2000L, 3500L, 1000L,
                41899710L, "NT$ 41,899,710",
                List.of(order)
        );

        byte[] serialized = serializer.serialize(original);
        DashboardMetricsResponse deserialized = serializer.deserialize(serialized);

        assertThat(deserialized).isEqualTo(original);
    }

    @Test
    @SuppressWarnings("unchecked")
    void failOpenCacheFallsBackToLoaderOnRedisErrorButRethrowsLoaderExceptions() {
        Cache brokenDelegate = mock(Cache.class);
        when(brokenDelegate.getName()).thenReturn(CacheNames.DASHBOARD_METRICS);
        when(brokenDelegate.get(eq("summary"), any(Callable.class)))
                .thenThrow(new RedisConnectionFailureException("Redis unreachable"));

        CacheManager failOpenManager = new RedisConfig.FailOpenCacheManager(new CacheManager() {
            @Override
            public Cache getCache(String name) {
                return brokenDelegate;
            }

            @Override
            public java.util.Collection<String> getCacheNames() {
                return List.of(CacheNames.DASHBOARD_METRICS);
            }
        });

        Cache cache = failOpenManager.getCache(CacheNames.DASHBOARD_METRICS);
        assertThat(cache).isNotNull();
        String fallback = cache.get("summary", () -> "db-result");
        assertThat(fallback).isEqualTo("db-result");

        Cache dbErrorDelegate = mock(Cache.class);
        when(dbErrorDelegate.getName()).thenReturn(CacheNames.DASHBOARD_METRICS);
        Callable<String> failingLoader = () -> {
            throw new IllegalStateException("DB down");
        };
        when(dbErrorDelegate.get(eq("summary"), any(Callable.class)))
                .thenThrow(new Cache.ValueRetrievalException("summary", failingLoader, new IllegalStateException("DB down")));

        Cache dbErrorCache = new RedisConfig.FailOpenCache(dbErrorDelegate);
        assertThatThrownBy(() -> dbErrorCache.get("summary", failingLoader))
                .isInstanceOf(Cache.ValueRetrievalException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void dashboardCacheInvalidatorDefersEvictionUntilAfterCommit() {
        CacheManager cacheManager = mock(CacheManager.class);
        Cache cache = mock(Cache.class);
        when(cacheManager.getCache(CacheNames.DASHBOARD_METRICS)).thenReturn(cache);

        DashboardCacheInvalidator invalidator = new DashboardCacheInvalidator(cacheManager);
        TransactionSynchronizationManager.initSynchronization();

        invalidator.evictAfterCommit();
        verify(cache, never()).evict(any());

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(cache).evict(CacheNames.DASHBOARD_SUMMARY_KEY);
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisTokenBlacklistRevokesChecksAndFailsOpenOnRedisError() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(valueOps);

        RedisTokenBlacklistService service = new RedisTokenBlacklistService(template);
        service.revoke("jti-123", Duration.ofSeconds(120));
        verify(valueOps).set("orderflow:auth:blacklist:jti-123", "1", Duration.ofSeconds(120));

        service.revoke("jti-expired", Duration.ZERO);
        verify(valueOps, never()).set(eq("orderflow:auth:blacklist:jti-expired"), any(), any(Duration.class));

        when(template.hasKey("orderflow:auth:blacklist:jti-123")).thenReturn(true);
        assertThat(service.isRevoked("jti-123")).isTrue();

        when(template.hasKey("orderflow:auth:blacklist:jti-err"))
                .thenThrow(new RedisConnectionFailureException("timeout"));
        assertThat(service.isRevoked("jti-err")).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisRateLimiterParsesLuaResultAndFailsOpenOnRedisError() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        Clock fixedClock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000L), ZoneOffset.UTC);
        RedisRateLimiterService service = new RedisRateLimiterService(template, fixedClock);

        when(template.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(1L, 9L, 0L))
                .thenReturn(List.of(0L, 0L, 45_200L))
                .thenThrow(new RedisConnectionFailureException("connection reset"));

        RateLimiterService.RateLimitResult allowed = service.consume("login:1.2.3.4", 10, Duration.ofSeconds(60));
        assertThat(allowed.allowed()).isTrue();
        assertThat(allowed.remaining()).isEqualTo(9);

        RateLimiterService.RateLimitResult denied = service.consume("login:1.2.3.4", 10, Duration.ofSeconds(60));
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.remaining()).isZero();
        assertThat(denied.retryAfterSeconds()).isEqualTo(46L);

        RateLimiterService.RateLimitResult failOpen = service.consume("login:1.2.3.4", 10, Duration.ofSeconds(60));
        assertThat(failOpen.allowed()).isTrue();
    }
}
