package com.orderflow.security;

import com.orderflow.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    private final AppProperties properties = new AppProperties(
            new AppProperties.Cors(List.of("http://localhost:5173")),
            new AppProperties.Jwt("unit-test-secret-key-must-be-at-least-32-bytes-long", 3600),
            new AppProperties.Admin(new AppProperties.Admin.Demo(true, "demo@example.com", "secret")),
            new AppProperties.Supabase("https://demo.supabase.co", 3600),
            new AppProperties.Webhook("", 3000)
    );

    private final JwtTokenService tokenService = new JwtTokenService(properties);

    @Test
    void issuesAndParsesAdminPrincipalClaims() {
        AdminPrincipal original = new AdminPrincipal(
                "demo-admin-session",
                "demo@example.com",
                "Demo Administrator",
                "admin",
                true
        );

        String jwt = tokenService.issueToken(original);
        String secondJwt = tokenService.issueToken(original);
        Optional<AdminPrincipal> parsed = tokenService.parseToken(jwt);
        Optional<JwtTokenService.ParsedToken> details = tokenService.parseTokenDetails(jwt);
        Optional<JwtTokenService.ParsedToken> secondDetails = tokenService.parseTokenDetails(secondJwt);

        assertThat(parsed).isPresent();
        assertThat(parsed.get()).isEqualTo(original);
        assertThat(details).isPresent();
        assertThat(details.get().jti()).isNotBlank();
        assertThat(details.get().expiresAt()).isNotNull();
        assertThat(secondDetails).isPresent();
        assertThat(secondDetails.get().jti()).isNotEqualTo(details.get().jti());
    }

    @Test
    void rejectsTamperedOrInvalidToken() {
        assertThat(tokenService.parseToken("not.a.valid.jwt")).isEmpty();
    }
}
