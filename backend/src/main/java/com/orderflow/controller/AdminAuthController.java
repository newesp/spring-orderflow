package com.orderflow.controller;

import com.orderflow.dto.auth.LoginRequest;
import com.orderflow.dto.auth.LoginResponse;
import com.orderflow.dto.common.ApiResponse;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.service.AdminAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Authentication", description = "Admin login (Demo JWT & Supabase SSO) and session profile")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    public AdminAuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/login")
    @Operation(summary = "Login with demo credentials or Supabase access_token")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
        LoginResponse response;
        if (request.accessToken() != null && !request.accessToken().isBlank()) {
            response = adminAuthService.loginWithSupabaseToken(request.accessToken());
        } else {
            response = adminAuthService.loginWithDemoCredentials(request.email(), request.password());
        }
        return ResponseEntity.ok(ApiResponse.ok("Login successful", response));
    }

    @PostMapping("/login/supabase")
    @Operation(summary = "Login exclusively with Supabase access_token (JWKS verified)")
    public ResponseEntity<ApiResponse<LoginResponse>> loginWithSupabase(@RequestBody LoginRequest request) {
        LoginResponse response = adminAuthService.loginWithSupabaseToken(request.accessToken());
        return ResponseEntity.ok(ApiResponse.ok("Authenticated successfully as Administrator", response));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout (stateless JWT client discard acknowledgement)")
    public ResponseEntity<ApiResponse<Void>> logout() {
        return ResponseEntity.ok(ApiResponse.okMessage("Logged out successfully"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated administrator profile")
    public ResponseEntity<ApiResponse<AdminPrincipal>> me(@AuthenticationPrincipal AdminPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(principal));
    }
}
