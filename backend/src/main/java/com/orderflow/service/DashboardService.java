package com.orderflow.service;

import com.orderflow.config.CacheNames;
import com.orderflow.domain.entity.CustomerView;
import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.dashboard.DashboardMetricsResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.repository.OrderRepository;
import com.orderflow.repository.ProductRepository;
import com.orderflow.repository.ProfileRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final ProfileRepository profileRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public DashboardService(
            ProductRepository productRepository,
            ProfileRepository profileRepository,
            OrderRepository orderRepository,
            OrderService orderService
    ) {
        this.productRepository = productRepository;
        this.profileRepository = profileRepository;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    @Cacheable(cacheNames = CacheNames.DASHBOARD_METRICS, key = "'" + CacheNames.DASHBOARD_SUMMARY_KEY + "'", sync = true)
    @Transactional(readOnly = true)
    public DashboardMetricsResponse getMetrics() {
        ProductRepository.ProductStats productStats = productRepository.fetchProductStats();
        long totalProducts = productStats != null ? productStats.getTotalProducts() : 0L;
        long activeProducts = productStats != null ? productStats.getActiveProducts() : 0L;
        long totalCustomers = profileRepository.countByRole("customer");

        OrderRepository.OrderDashboardStats orderStats = orderRepository.fetchDashboardStats(
                OrderStatus.PENDING,
                OrderStatus.PROCESSING,
                OrderStatus.RECEIVED,
                OrderStatus.COMPLETED,
                OrderStatus.CANCELLED,
                CustomerService.REVENUE_STATUSES
        );

        long totalOrders = orderStats != null ? orderStats.getTotalOrders() : 0L;
        long pendingOrders = orderStats != null ? orderStats.getPendingOrders() : 0L;
        long processingOrders = orderStats != null ? orderStats.getProcessingOrders() : 0L;
        long receivedOrders = orderStats != null ? orderStats.getReceivedOrders() : 0L;
        long completedOrders = orderStats != null ? orderStats.getCompletedOrders() : 0L;
        long cancelledOrders = orderStats != null ? orderStats.getCancelledOrders() : 0L;
        long totalRevenue = orderStats != null ? orderStats.getTotalRevenue() : 0L;

        List<UUID> recentOrderIds = orderRepository.findRecentOrderIds(PageRequest.of(0, 6));
        List<OrderResponse> recentOrders;
        if (recentOrderIds.isEmpty()) {
            recentOrders = List.of();
        } else {
            List<Order> recent = orderRepository.findWithItemsByIdInOrderByCreatedAtDesc(recentOrderIds);
            Map<UUID, CustomerView> customerMap = orderService.loadCustomerMap(recent);
            recentOrders = recent.stream()
                    .map(o -> orderService.toOrderResponse(o, customerMap.get(o.getUserId())))
                    .toList();
        }

        return new DashboardMetricsResponse(
                totalProducts,
                activeProducts,
                totalCustomers,
                totalOrders,
                pendingOrders,
                processingOrders,
                receivedOrders,
                completedOrders,
                cancelledOrders,
                totalRevenue,
                CustomerService.formatNtd(totalRevenue),
                recentOrders
        );
    }
}
