package com.orderflow.dto.customer;

import com.orderflow.dto.order.OrderResponse;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CustomerDetailResponse(
        UUID id,
        String email,
        String displayName,
        String role,
        long ordersCount,
        long totalSpent,
        String formattedTotalSpent,
        OffsetDateTime createdAt,
        List<OrderResponse> orders
) {
}
