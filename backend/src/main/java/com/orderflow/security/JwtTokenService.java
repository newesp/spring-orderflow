package com.orderflow.security;

import com.orderflow.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtTokenService {

    private static final String ISSUER = "orderflow-backend";

    private final SecretKey signingKey;
    private final long expirationSeconds;

    public JwtTokenService(AppProperties properties) {
        String secret = properties.jwt().secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 bytes for HS256.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = properties.jwt().expirationSeconds() > 0
                ? properties.jwt().expirationSeconds()
                : 86400L;
    }

    public String issueToken(AdminPrincipal principal) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(expirationSeconds);

        return Jwts.builder()
                .issuer(ISSUER)
                .subject(principal.id())
                .claim("email", principal.email())
                .claim("name", principal.name())
                .claim("role", principal.role())
                .claim("is_demo", principal.demo())
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<AdminPrincipal> parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(ISSUER)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String id = claims.getSubject();
            if (id == null || id.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(new AdminPrincipal(
                    id,
                    claims.get("email", String.class),
                    claims.get("name", String.class),
                    claims.get("role", String.class),
                    Boolean.TRUE.equals(claims.get("is_demo", Boolean.class))
            ));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }
}
