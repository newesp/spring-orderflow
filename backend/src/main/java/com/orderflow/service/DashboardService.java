package com.orderflow.service;

import com.orderflow.domain.entity.CustomerView;
import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.dashboard.DashboardMetricsResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.repository.OrderRepository;
import com.orderflow.repository.ProductRepository;
import com.orderflow.repository.ProfileRepository;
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

    @Transactional(readOnly = true)
    public DashboardMetricsResponse getMetrics() {
        long totalProducts = productRepository.count();
        long activeProducts = productRepository.countByActiveTrue();
        long totalCustomers = profileRepository.countByRole("customer");

        long totalOrders = orderRepository.count();
        long pendingOrders = orderRepository.countByStatus(OrderStatus.PENDING);
        long processingOrders = orderRepository.countByStatus(OrderStatus.PROCESSING);
        long receivedOrders = orderRepository.countByStatus(OrderStatus.RECEIVED);
        long completedOrders = orderRepository.countByStatus(OrderStatus.COMPLETED);
        long cancelledOrders = orderRepository.countByStatus(OrderStatus.CANCELLED);

        long totalRevenue = orderRepository.sumTotalByStatusIn(CustomerService.REVENUE_STATUSES);

        List<Order> recent = orderRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 6));
        Map<UUID, CustomerView> customerMap = orderService.loadCustomerMap(recent);
        List<OrderResponse> recentOrders = recent.stream()
                .map(o -> orderService.toOrderResponse(o, customerMap.get(o.getUserId())))
                .toList();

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
