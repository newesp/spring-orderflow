package com.orderflow.controller;

import com.orderflow.dto.common.ApiResponse;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.customer.CustomerDetailResponse;
import com.orderflow.dto.customer.CustomerSummaryResponse;
import com.orderflow.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/customers")
@Tag(name = "Customers", description = "Customer intelligence, LTV aggregations, and order history")
public class AdminCustomerController {

    private final CustomerService customerService;

    public AdminCustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    @Operation(summary = "List customers with order count and lifetime value (LTV)")
    public ResponseEntity<ApiResponse<PageResponse<CustomerSummaryResponse>>> index(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "15") int perPage
    ) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.listCustomers(search, page, perPage)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get customer profile and full order history")
    public ResponseEntity<ApiResponse<CustomerDetailResponse>> show(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomer(id)));
    }
}
