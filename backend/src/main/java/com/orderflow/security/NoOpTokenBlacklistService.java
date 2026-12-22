package com.orderflow.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
public class NoOpTokenBlacklistService implements TokenBlacklistService {

    @Override
    public void revoke(String jti, Duration remainingTtl) {
        // Redis disabled: logout remains stateless client-side discard
    }

    @Override
    public boolean isRevoked(String jti) {
        return false;
    }
}
