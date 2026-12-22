package com.orderflow.service;

import com.orderflow.config.CacheNames;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class DashboardCacheInvalidator {

    private static final Logger log = LoggerFactory.getLogger(DashboardCacheInvalidator.class);

    private final CacheManager cacheManager;

    public DashboardCacheInvalidator(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evictNow();
                }
            });
        } else {
            evictNow();
        }
    }

    void evictNow() {
        try {
            Cache cache = cacheManager.getCache(CacheNames.DASHBOARD_METRICS);
            if (cache != null) {
                cache.evict(CacheNames.DASHBOARD_SUMMARY_KEY);
            }
        } catch (RuntimeException ex) {
            log.warn("Failed to evict dashboard metrics cache: {}", ex.getMessage());
        }
    }
}
