package com.orderflow.security;

import java.time.Duration;

public interface TokenBlacklistService {

    void revoke(String jti, Duration remainingTtl);

    boolean isRevoked(String jti);
}
