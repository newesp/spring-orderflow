package com.orderflow.service;

import com.orderflow.config.AppProperties;
import com.orderflow.dto.auth.LoginResponse;
import com.orderflow.exception.ApiException;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.security.JwtTokenService;
import com.orderflow.security.SupabaseJwksService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class AdminAuthService {

    private final AppProperties properties;
    private final JwtTokenService jwtTokenService;
    private final SupabaseJwksService supabaseJwksService;

    public AdminAuthService(
            AppProperties properties,
            JwtTokenService jwtTokenService,
            SupabaseJwksService supabaseJwksService
    ) {
        this.properties = properties;
        this.jwtTokenService = jwtTokenService;
        this.supabaseJwksService = supabaseJwksService;
    }

    public LoginResponse loginWithDemoCredentials(String email, String password) {
        AppProperties.Admin.Demo demo = properties.admin() != null ? properties.admin().demo() : null;
        if (demo == null || !demo.enabled()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid administrative credentials or demo access is disabled.");
        }

        String expectedEmail = demo.email() != null ? demo.email() : "";
        String expectedPassword = demo.password() != null ? demo.password() : "";

        if (expectedEmail.isBlank() || expectedPassword.isBlank() || email == null || password == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid administrative credentials or demo access is disabled.");
        }

        boolean emailMatch = MessageDigest.isEqual(
                expectedEmail.getBytes(StandardCharsets.UTF_8),
                email.getBytes(StandardCharsets.UTF_8)
        );
        boolean passwordMatch = MessageDigest.isEqual(
                expectedPassword.getBytes(StandardCharsets.UTF_8),
                password.getBytes(StandardCharsets.UTF_8)
        );

        if (!emailMatch || !passwordMatch) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid administrative credentials or demo access is disabled.");
        }

        AdminPrincipal principal = new AdminPrincipal(
                "demo-admin-session",
                email,
                "Demo Administrator",
                "admin",
                true
        );

        return issueLoginResponse(principal);
    }

    public LoginResponse loginWithSupabaseToken(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "access_token is required.");
        }
        AdminPrincipal principal = supabaseJwksService.validateAccessToken(accessToken);
        return issueLoginResponse(principal);
    }

    private LoginResponse issueLoginResponse(AdminPrincipal principal) {
        String token = jwtTokenService.issueToken(principal);
        return new LoginResponse(token, "Bearer", jwtTokenService.getExpirationSeconds(), principal);
    }
}
