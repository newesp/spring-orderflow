package com.orderflow.dto.auth;

import com.orderflow.security.AdminPrincipal;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        AdminPrincipal user
) {
}
