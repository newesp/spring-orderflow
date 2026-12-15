package com.orderflow.dto.auth;

public record LoginRequest(
        String email,
        String password,
        String accessToken
) {
}
