package com.orderflow.service;

import com.orderflow.domain.entity.CustomerView;
import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.exception.InvalidOrderStatusTransitionException;
import com.orderflow.exception.ResourceNotFoundException;
import com.orderflow.repository.CustomerViewRepository;
import com.orderflow.repository.OrderRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerViewRepository customerViewRepository;
    private final IntegrationService integrationService;
    private final DashboardCacheInvalidator dashboardCacheInvalidator;

    public OrderService(
            OrderRepository orderRepository,
            CustomerViewRepository customerViewRepository,
            IntegrationService integrationService,
            DashboardCacheInvalidator dashboardCacheInvalidator
    ) {
        this.orderRepository = orderRepository;
        this.customerViewRepository = customerViewRepository;
        this.integrationService = integrationService;
        this.dashboardCacheInvalidator = dashboardCacheInvalidator;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listOrders(String search, String status, int page, int perPage) {
        Set<UUID> matchedCustomerIds = null;
        if (search != null && !search.isBlank()) {
            matchedCustomerIds = customerViewRepository
                    .search(search.trim(), PageRequest.of(0, 200))
                    .stream()
                    .map(CustomerView::getId)
                    .collect(Collectors.toSet());
        }

        final Set<UUID> customerIdsForSearch = matchedCustomerIds;
        Specification<Order> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                List<Predicate> orPredicates = new ArrayList<>();
                orPredicates.add(cb.like(cb.lower(root.get("id").as(String.class)), pattern));
                orPredicates.add(cb.like(cb.lower(root.get("userId").as(String.class)), pattern));
                if (customerIdsForSearch != null && !customerIdsForSearch.isEmpty()) {
                    orPredicates.add(root.get("userId").in(customerIdsForSearch));
                }
                predicates.add(cb.or(orPredicates.toArray(new Predicate[0])));
            }
            if (status != null && !status.isBlank()) {
                try {
                    OrderStatus parsed = OrderStatus.fromValue(status);
                    predicates.add(cb.equal(root.get("status"), parsed));
                } catch (IllegalArgumentException ignored) {
                    // Ignore unknown status filter
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page - 1),
                Math.min(Math.max(perPage, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderPage = orderRepository.findAll(spec, pageable);
        Map<UUID, CustomerView> customerMap = loadCustomerMap(orderPage.getContent());

        Page<OrderResponse> mapped = orderPage.map(order -> toOrderResponse(order, customerMap.get(order.getUserId())));
        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID id) {
        Order order = orderRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
        CustomerView customer = customerViewRepository.findById(order.getUserId()).orElse(null);
        return toOrderResponse(order, customer);
    }

    @Transactional
    public OrderResponse transitionStatus(UUID orderId, OrderStatus targetStatus) {
        Order lockedOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        OrderStatus currentStatus = lockedOrder.getStatus();
        if (currentStatus == targetStatus) {
            CustomerView customer = customerViewRepository.findById(lockedOrder.getUserId()).orElse(null);
            return toOrderResponse(lockedOrder, customer);
        }

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new InvalidOrderStatusTransitionException(currentStatus.getValue(), targetStatus.getValue());
        }

        lockedOrder.setStatus(targetStatus);
        Order saved = orderRepository.save(lockedOrder);

        String idStr = saved.getId().toString();
        String fromStr = currentStatus.getValue();
        String toStr = targetStatus.getValue();
        int total = saved.getTotal() != null ? saved.getTotal() : 0;

        dashboardCacheInvalidator.evictAfterCommit();

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    integrationService.handleOrderStatusChanged(idStr, fromStr, toStr, total);
                }
            });
        } else {
            integrationService.handleOrderStatusChanged(idStr, fromStr, toStr, total);
        }

        CustomerView customer = customerViewRepository.findById(saved.getUserId()).orElse(null);
        return toOrderResponse(saved, customer);
    }

    public Map<UUID, CustomerView> loadCustomerMap(List<Order> orders) {
        Set<UUID> userIds = orders.stream().map(Order::getUserId).collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return customerViewRepository.findByIdIn(userIds).stream()
                .collect(Collectors.toMap(CustomerView::getId, Function.identity(), (a, b) -> a));
    }

    public OrderResponse toOrderResponse(Order order, CustomerView customer) {
        // Trigger lazy load inside transaction if needed
        order.getOrderItems().size();
        String name = customer != null ? customer.getDisplayName() : null;
        String email = customer != null ? customer.getEmail() : null;
        return OrderResponse.from(order, name, email);
    }
}
