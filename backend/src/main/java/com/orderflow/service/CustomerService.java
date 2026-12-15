package com.orderflow.service;

import com.orderflow.domain.entity.CustomerView;
import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.customer.CustomerDetailResponse;
import com.orderflow.dto.customer.CustomerSummaryResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.exception.ResourceNotFoundException;
import com.orderflow.repository.CustomerViewRepository;
import com.orderflow.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CustomerService {

    public static final Set<OrderStatus> REVENUE_STATUSES = Set.of(
            OrderStatus.PROCESSING,
            OrderStatus.RECEIVED,
            OrderStatus.COMPLETED
    );

    private final CustomerViewRepository customerViewRepository;
    private final OrderRepository orderRepository;

    public CustomerService(CustomerViewRepository customerViewRepository, OrderRepository orderRepository) {
        this.customerViewRepository = customerViewRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerSummaryResponse> listCustomers(String search, int page, int perPage) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page - 1),
                Math.min(Math.max(perPage, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<CustomerView> customers = customerViewRepository.search(search, pageable);
        List<UUID> ids = customers.stream().map(CustomerView::getId).toList();

        Map<UUID, OrderRepository.CustomerOrderStats> statsMap = ids.isEmpty()
                ? Map.of()
                : orderRepository.findCustomerOrderStats(ids, REVENUE_STATUSES).stream()
                .collect(Collectors.toMap(OrderRepository.CustomerOrderStats::getUserId, Function.identity()));

        Page<CustomerSummaryResponse> mapped = customers.map(c -> {
            OrderRepository.CustomerOrderStats stats = statsMap.get(c.getId());
            long ordersCount = stats != null ? stats.getOrdersCount() : 0L;
            long totalSpent = stats != null ? stats.getTotalSpent() : 0L;
            return new CustomerSummaryResponse(
                    c.getId(),
                    c.getEmail(),
                    c.getDisplayName(),
                    c.getRole(),
                    ordersCount,
                    totalSpent,
                    formatNtd(totalSpent),
                    c.getCreatedAt()
            );
        });

        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public CustomerDetailResponse getCustomer(UUID id) {
        CustomerView customer = customerViewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + id));

        List<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(id);
        long totalSpent = orders.stream()
                .filter(o -> REVENUE_STATUSES.contains(o.getStatus()))
                .mapToLong(o -> o.getTotal() != null ? o.getTotal() : 0)
                .sum();

        List<OrderResponse> orderResponses = orders.stream()
                .map(o -> OrderResponse.from(o, customer.getDisplayName(), customer.getEmail()))
                .toList();

        return new CustomerDetailResponse(
                customer.getId(),
                customer.getEmail(),
                customer.getDisplayName(),
                customer.getRole(),
                orders.size(),
                totalSpent,
                formatNtd(totalSpent),
                customer.getCreatedAt(),
                orderResponses
        );
    }

    public static String formatNtd(long amount) {
        return "NT$ " + NumberFormat.getIntegerInstance(Locale.US).format(amount);
    }
}
