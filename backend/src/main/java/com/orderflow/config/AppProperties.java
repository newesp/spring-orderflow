package com.orderflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Cors cors,
        Jwt jwt,
        Admin admin,
        Supabase supabase,
        Webhook webhook
) {
    public record Cors(List<String> allowedOrigins) {}

    public record Jwt(String secret, long expirationSeconds) {}

    public record Admin(Demo demo) {
        public record Demo(boolean enabled, String email, String password) {}
    }

    public record Supabase(String url, long jwksCacheSeconds) {}

    public record Webhook(String url, int timeoutMs) {}
}
