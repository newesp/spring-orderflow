package com.orderflow.security;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AdminPrincipal(
        String id,
        String email,
        String name,
        String role,
        @JsonProperty("is_demo") boolean demo
) {
}
