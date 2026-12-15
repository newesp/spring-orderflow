package com.orderflow.security;

import com.orderflow.config.AppProperties;
import com.orderflow.domain.entity.Profile;
import com.orderflow.exception.ApiException;
import com.orderflow.exception.ForbiddenAdminException;
import com.orderflow.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupabaseJwksServiceTest {

    private static final String SUPABASE_URL = "https://demo-project.supabase.co";

    @Mock
    private ProfileRepository profileRepository;

    private AppProperties properties;

    @BeforeEach
    void setUp() {
        properties = new AppProperties(
                new AppProperties.Cors(List.of()),
                new AppProperties.Jwt("unit-test-secret-key-must-be-at-least-32-bytes-long", 3600),
                new AppProperties.Admin(new AppProperties.Admin.Demo(false, "", "")),
                new AppProperties.Supabase(SUPABASE_URL, 3600),
                new AppProperties.Webhook("", 3000)
        );
    }

    @Test
    void validatesAdminTokenAndReturnsFormalAdminPrincipal() {
        UUID adminId = UUID.randomUUID();
        Jwt mockJwt = buildJwt(adminId.toString(), SUPABASE_URL + "/auth/v1", List.of("authenticated"), "boss@store.com");

        Profile profile = new Profile();
        profile.setId(adminId);
        profile.setDisplayName("Store Boss");
        profile.setRole("admin");
        when(profileRepository.findById(adminId)).thenReturn(Optional.of(profile));

        SupabaseJwksService service = stubbedService(mockJwt);
        AdminPrincipal principal = service.validateAccessToken("fake-token");

        assertThat(principal.id()).isEqualTo(adminId.toString());
        assertThat(principal.email()).isEqualTo("boss@store.com");
        assertThat(principal.name()).isEqualTo("Store Boss");
        assertThat(principal.demo()).isFalse();
    }

    @Test
    void rejectsNonAdminProfileWithForbidden() {
        UUID customerId = UUID.randomUUID();
        Jwt mockJwt = buildJwt(customerId.toString(), SUPABASE_URL + "/auth/v1", List.of("authenticated"), "cust@store.com");

        Profile profile = new Profile();
        profile.setId(customerId);
        profile.setRole("customer");
        when(profileRepository.findById(customerId)).thenReturn(Optional.of(profile));

        SupabaseJwksService service = stubbedService(mockJwt);

        assertThatThrownBy(() -> service.validateAccessToken("fake-token"))
                .isInstanceOf(ForbiddenAdminException.class);
    }

    @Test
    void rejectsWrongIssuerWithUnauthorized() {
        UUID userId = UUID.randomUUID();
        Jwt mockJwt = buildJwt(userId.toString(), "https://evil.example.com/auth/v1", List.of("authenticated"), "a@b.com");

        SupabaseJwksService service = stubbedService(mockJwt);

        assertThatThrownBy(() -> service.validateAccessToken("fake-token"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("issuer");
    }

    private SupabaseJwksService stubbedService(Jwt jwtToReturn) {
        return new SupabaseJwksService(properties, profileRepository) {
            @Override
            protected Jwt decodeToken(String accessToken, String supabaseUrl) {
                return jwtToReturn;
            }
        };
    }

    private Jwt buildJwt(String sub, String iss, List<String> aud, String email) {
        return new Jwt(
                "raw-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", sub, "iss", iss, "aud", aud, "email", email)
        );
    }
}
