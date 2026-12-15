package com.orderflow.dto.order;

import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID userId,
        String customerName,
        String customerEmail,
        OrderStatus status,
        List<String> allowedNextStatuses,
        Integer total,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<OrderItemResponse> orderItems
) {
    public static OrderResponse from(Order order, String customerName, String customerEmail) {
        List<OrderItemResponse> items = order.getOrderItems() == null
                ? List.of()
                : order.getOrderItems().stream().map(OrderItemResponse::from).toList();
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                customerName,
                customerEmail,
                order.getStatus(),
                order.getStatus().allowedNextStatusValues(),
                order.getTotal(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items
        );
    }
}
