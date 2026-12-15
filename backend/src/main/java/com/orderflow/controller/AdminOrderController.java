package com.orderflow.controller;

import com.orderflow.domain.enums.OrderStatus;
import com.orderflow.dto.common.ApiResponse;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.order.OrderResponse;
import com.orderflow.dto.order.UpdateOrderStatusRequest;
import com.orderflow.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/orders")
@Tag(name = "Orders", description = "Order queries and directional status state machine")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @Operation(summary = "List orders with optional search, status filter, and pagination")
    public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> index(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "15") int perPage
    ) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.listOrders(search, status, page, perPage)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order snapshot details and order items")
    public ResponseEntity<ApiResponse<OrderResponse>> show(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(orderService.getOrder(id)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Transition order lifecycle status according to directional state machine rules")
    public ResponseEntity<ApiResponse<OrderResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        OrderStatus targetStatus = OrderStatus.fromValue(request.status());
        OrderResponse updated = orderService.transitionStatus(id, targetStatus);
        return ResponseEntity.ok(ApiResponse.ok(
                "Order status updated to " + targetStatus.getValue(),
                updated
        ));
    }
}
