package com.orderflow.controller;

import com.orderflow.config.RedisProperties;
import com.orderflow.dto.auth.LoginRequest;
import com.orderflow.dto.auth.LoginResponse;
import com.orderflow.dto.common.ApiResponse;
import com.orderflow.exception.RateLimitExceededException;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.security.JwtTokenService;
import com.orderflow.security.RateLimiterService;
import com.orderflow.security.TokenBlacklistService;
import com.orderflow.service.AdminAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Authentication", description = "Admin login (Demo JWT & Supabase SSO) and session profile")
public class AdminAuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AdminAuthService adminAuthService;
    private final JwtTokenService jwtTokenService;
    private final TokenBlacklistService tokenBlacklistService;
    private final RateLimiterService rateLimiterService;
    private final RedisProperties redisProperties;

    public AdminAuthController(
            AdminAuthService adminAuthService,
            JwtTokenService jwtTokenService,
            TokenBlacklistService tokenBlacklistService,
            RateLimiterService rateLimiterService,
            RedisProperties redisProperties
    ) {
        this.adminAuthService = adminAuthService;
        this.jwtTokenService = jwtTokenService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.rateLimiterService = rateLimiterService;
        this.redisProperties = redisProperties;
    }

    @PostMapping("/login")
    @Operation(summary = "Login with demo credentials or Supabase access_token")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        RateLimiterService.RateLimitResult limit = enforceLoginRateLimit(httpRequest);

        LoginResponse response;
        if (request.accessToken() != null && !request.accessToken().isBlank()) {
            response = adminAuthService.loginWithSupabaseToken(request.accessToken());
        } else {
            response = adminAuthService.loginWithDemoCredentials(request.email(), request.password());
        }
        return ResponseEntity.ok()
                .header("X-RateLimit-Limit", String.valueOf(limit.limit()))
                .header("X-RateLimit-Remaining", String.valueOf(limit.remaining()))
                .body(ApiResponse.ok("Login successful", response));
    }

    @PostMapping("/login/supabase")
    @Operation(summary = "Login exclusively with Supabase access_token (JWKS verified)")
    public ResponseEntity<ApiResponse<LoginResponse>> loginWithSupabase(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        RateLimiterService.RateLimitResult limit = enforceLoginRateLimit(httpRequest);
        LoginResponse response = adminAuthService.loginWithSupabaseToken(request.accessToken());
        return ResponseEntity.ok()
                .header("X-RateLimit-Limit", String.valueOf(limit.limit()))
                .header("X-RateLimit-Remaining", String.valueOf(limit.remaining()))
                .body(ApiResponse.ok("Authenticated successfully as Administrator", response));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout and revoke active JWT jti in Redis when enabled")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String token = authHeader.substring(BEARER_PREFIX.length()).trim();
            jwtTokenService.parseTokenDetails(token).ifPresent(parsed -> {
                if (parsed.jti() != null && parsed.expiresAt() != null) {
                    Duration remaining = Duration.between(Instant.now(), parsed.expiresAt());
                    tokenBlacklistService.revoke(parsed.jti(), remaining);
                }
            });
        }
        return ResponseEntity.ok(ApiResponse.okMessage("Logged out successfully"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated administrator profile")
    public ResponseEntity<ApiResponse<AdminPrincipal>> me(@AuthenticationPrincipal AdminPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(principal));
    }

    private RateLimiterService.RateLimitResult enforceLoginRateLimit(HttpServletRequest request) {
        RedisProperties.RateLimit rateLimit = redisProperties.resolvedRateLimit();
        String clientIp = resolveClientIp(request);
        RateLimiterService.RateLimitResult result = rateLimiterService.consume(
                "login:" + clientIp,
                rateLimit.resolvedLoginMaxRequests(),
                Duration.ofSeconds(rateLimit.resolvedLoginWindowSeconds())
        );
        if (!result.allowed()) {
            throw new RateLimitExceededException(result.retryAfterSeconds());
        }
        return result;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int commaIdx = forwarded.indexOf(',');
            String firstIp = commaIdx >= 0 ? forwarded.substring(0, commaIdx) : forwarded;
            if (!firstIp.isBlank()) {
                return firstIp.trim();
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "unknown";
    }
}
