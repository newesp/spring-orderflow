package com.orderflow.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.orderflow.dto.dashboard.DashboardMetricsResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Configuration
@EnableCaching
public class RedisConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(RedisConfig.class);

    public static ObjectMapper createRedisObjectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }

    public static Jackson2JsonRedisSerializer<DashboardMetricsResponse> dashboardMetricsSerializer() {
        return new Jackson2JsonRedisSerializer<>(createRedisObjectMapper(), DashboardMetricsResponse.class);
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
    public CacheManager redisCacheManager(
            RedisConnectionFactory connectionFactory,
            RedisProperties redisProperties
    ) {
        Duration dashboardTtl = Duration.ofSeconds(redisProperties.resolvedDashboardCacheTtlSeconds());

        RedisCacheConfiguration baseConfig = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .entryTtl(dashboardTtl);

        RedisCacheConfiguration dashboardConfig = baseConfig
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(dashboardMetricsSerializer()));

        RedisCacheManager delegate = RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(baseConfig)
                .withInitialCacheConfigurations(Map.of(CacheNames.DASHBOARD_METRICS, dashboardConfig))
                .transactionAware()
                .build();
        delegate.initializeCaches();

        return new FailOpenCacheManager(delegate);
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
    public CacheManager noOpCacheManager() {
        return new NoOpCacheManager();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
                log.warn("Redis cache '{}' get failed for key '{}'; falling back to DB: {}",
                        cache.getName(), key, ex.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
                log.warn("Redis cache '{}' put failed for key '{}': {}", cache.getName(), key, ex.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
                log.warn("Redis cache '{}' evict failed for key '{}': {}", cache.getName(), key, ex.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException ex, Cache cache) {
                log.warn("Redis cache '{}' clear failed: {}", cache.getName(), ex.getMessage());
            }
        };
    }

    public static final class FailOpenCacheManager implements CacheManager {

        private final CacheManager delegate;

        public FailOpenCacheManager(CacheManager delegate) {
            this.delegate = delegate;
        }

        @Override
        public Cache getCache(String name) {
            Cache cache = delegate.getCache(name);
            return cache != null ? new FailOpenCache(cache) : null;
        }

        @Override
        public Collection<String> getCacheNames() {
            return delegate.getCacheNames();
        }
    }

    public static final class FailOpenCache implements Cache {

        private final Cache delegate;

        public FailOpenCache(Cache delegate) {
            this.delegate = delegate;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public Object getNativeCache() {
            return delegate.getNativeCache();
        }

        @Override
        public ValueWrapper get(Object key) {
            try {
                return delegate.get(key);
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' get failed for key '{}'; falling back to DB: {}",
                        getName(), key, ex.getMessage());
                return null;
            }
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            try {
                return delegate.get(key, type);
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' get(type) failed for key '{}'; falling back to DB: {}",
                        getName(), key, ex.getMessage());
                return null;
            }
        }

        @Override
        public <T> T get(Object key, Callable<T> valueLoader) {
            AtomicReference<T> loadedValue = new AtomicReference<>();
            AtomicBoolean wasLoaded = new AtomicBoolean(false);
            try {
                return delegate.get(key, () -> {
                    T val = valueLoader.call();
                    loadedValue.set(val);
                    wasLoaded.set(true);
                    return val;
                });
            } catch (ValueRetrievalException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' sync-get failed for key '{}'; falling back to DB: {}",
                        getName(), key, ex.getMessage());
                if (wasLoaded.get()) {
                    return loadedValue.get();
                }
                try {
                    return valueLoader.call();
                } catch (Exception loaderEx) {
                    throw new ValueRetrievalException(key, valueLoader, loaderEx);
                }
            }
        }

        @Override
        public void put(Object key, Object value) {
            try {
                delegate.put(key, value);
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' put failed for key '{}': {}", getName(), key, ex.getMessage());
            }
        }

        @Override
        public void evict(Object key) {
            try {
                delegate.evict(key);
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' evict failed for key '{}': {}", getName(), key, ex.getMessage());
            }
        }

        @Override
        public void clear() {
            try {
                delegate.clear();
            } catch (RuntimeException ex) {
                log.warn("Redis cache '{}' clear failed: {}", getName(), ex.getMessage());
            }
        }
    }
}
