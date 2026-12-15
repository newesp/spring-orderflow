package com.orderflow.dto.dashboard;

import com.orderflow.dto.order.OrderResponse;

import java.util.List;

public record DashboardMetricsResponse(
        long totalProducts,
        long activeProducts,
        long totalCustomers,
        long totalOrders,
        long pendingOrders,
        long processingOrders,
        long receivedOrders,
        long completedOrders,
        long cancelledOrders,
        long totalRevenue,
        String formattedTotalRevenue,
        List<OrderResponse> recentOrders
) {
}
