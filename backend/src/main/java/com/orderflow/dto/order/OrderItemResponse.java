package com.orderflow.dto.order;

import com.orderflow.domain.entity.OrderItem;

import java.util.UUID;

public record OrderItemResponse(
        Long id,
        UUID productId,
        String productName,
        Integer unitPrice,
        Integer quantity,
        Integer lineTotal
) {
    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal()
        );
    }
}
