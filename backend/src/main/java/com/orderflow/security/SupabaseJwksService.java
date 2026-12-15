package com.orderflow.security;

import com.orderflow.config.AppProperties;
import com.orderflow.domain.entity.Profile;
import com.orderflow.exception.ApiException;
import com.orderflow.exception.ForbiddenAdminException;
import com.orderflow.repository.ProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Validates Supabase Access Tokens against Supabase JWKS public keys and verifies
 * that the corresponding public.profiles row has role = 'admin'.
 */
@Service
public class SupabaseJwksService {

    private static final Logger log = LoggerFactory.getLogger(SupabaseJwksService.class);

    private final AppProperties properties;
    private final ProfileRepository profileRepository;
    private volatile JwtDecoder cachedDecoder;

    public SupabaseJwksService(AppProperties properties, ProfileRepository profileRepository) {
        this.properties = properties;
        this.profileRepository = profileRepository;
    }

    public AdminPrincipal validateAccessToken(String accessToken) {
        String supabaseUrl = resolveSupabaseUrl();
        Jwt jwt = decodeToken(accessToken, supabaseUrl);

        String sub = jwt.getSubject();
        if (sub == null || sub.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Supabase access token is missing sub claim.");
        }

        String expectedIssuer = supabaseUrl + "/auth/v1";
        String actualIssuer = jwt.getIssuer() != null ? jwt.getIssuer().toString() : "";
        if (!expectedIssuer.equals(actualIssuer)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Supabase token issuer.");
        }

        List<String> audience = jwt.getAudience();
        if (audience == null || !audience.contains("authenticated")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Supabase token audience.");
        }

        UUID userId;
        try {
            userId = UUID.fromString(sub);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Supabase token sub is not a valid UUID.");
        }

        Profile profile = profileRepository.findById(userId).orElse(null);
        if (profile == null || !"admin".equals(profile.getRole())) {
            throw new ForbiddenAdminException("User does not have administrator privileges in profiles table.");
        }

        String email = jwt.getClaimAsString("email");
        String displayName = profile.getDisplayName() != null ? profile.getDisplayName() : "Admin";
        if (email == null || email.isBlank()) {
            email = displayName + "@supabase.user";
        }

        return new AdminPrincipal(userId.toString(), email, displayName, "admin", false);
    }

    protected Jwt decodeToken(String accessToken, String supabaseUrl) {
        try {
            return getOrCreateDecoder(supabaseUrl).decode(accessToken);
        } catch (JwtException ex) {
            log.warn("Supabase JWT verification failed: {}", ex.getMessage());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid or expired Supabase access token.", ex);
        }
    }

    private JwtDecoder getOrCreateDecoder(String supabaseUrl) {
        if (cachedDecoder == null) {
            synchronized (this) {
                if (cachedDecoder == null) {
                    String jwksUrl = supabaseUrl + "/auth/v1/.well-known/jwks.json";
                    cachedDecoder = NimbusJwtDecoder.withJwkSetUri(jwksUrl).build();
                }
            }
        }
        return cachedDecoder;
    }

    private String resolveSupabaseUrl() {
        String raw = properties.supabase() != null ? properties.supabase().url() : null;
        if (raw == null || raw.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SUPABASE_URL is not configured.");
        }
        return raw.endsWith("/") ? raw.substring(0, raw.length() - 1) : raw;
    }
}
