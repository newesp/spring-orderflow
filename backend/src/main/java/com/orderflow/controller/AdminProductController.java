package com.orderflow.controller;

import com.orderflow.dto.common.ApiResponse;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.product.ProductRequest;
import com.orderflow.dto.product.ProductResponse;
import com.orderflow.security.AdminPrincipal;
import com.orderflow.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/products")
@Tag(name = "Products", description = "Product catalog CRUD and active status toggling")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List products with optional search, status filter, and pagination")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> index(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "15") int perPage
    ) {
        return ResponseEntity.ok(ApiResponse.ok(productService.listProducts(search, status, page, perPage)));
    }

    @PostMapping
    @Operation(summary = "Create a new catalog product")
    public ResponseEntity<ApiResponse<ProductResponse>> store(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product created successfully", created));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product details by UUID")
    public ResponseEntity<ApiResponse<ProductResponse>> show(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(productService.getProduct(id)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update product details and record integration audit log")
    public ResponseEntity<ApiResponse<ProductResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody ProductRequest request
    ) {
        ProductResponse updated = productService.updateProduct(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Toggle product active visibility status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleStatus(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok("Product status updated", productService.toggleStatus(id)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete product (blocked for Demo Admin with HTTP 403)")
    public ResponseEntity<ApiResponse<Void>> destroy(
            @PathVariable UUID id,
            @AuthenticationPrincipal AdminPrincipal principal
    ) {
        productService.deleteProduct(id, principal);
        return ResponseEntity.ok(ApiResponse.okMessage("Product deleted successfully"));
    }
}
