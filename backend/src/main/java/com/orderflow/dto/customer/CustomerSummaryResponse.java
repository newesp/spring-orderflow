package com.orderflow.dto.customer;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CustomerSummaryResponse(
        UUID id,
        String email,
        String displayName,
        String role,
        long ordersCount,
        long totalSpent,
        String formattedTotalSpent,
        OffsetDateTime createdAt
) {
}
