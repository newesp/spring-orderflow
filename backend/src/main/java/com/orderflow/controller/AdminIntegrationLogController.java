package com.orderflow.controller;

import com.orderflow.dto.common.ApiResponse;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.integration.IntegrationLogResponse;
import com.orderflow.service.IntegrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/integration-logs")
@Tag(name = "Integration Logs", description = "Audit telemetry and webhook delivery records")
public class AdminIntegrationLogController {

    private final IntegrationService integrationService;

    public AdminIntegrationLogController(IntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @GetMapping
    @Operation(summary = "List integration logs with optional search, status, and event_type filters")
    public ResponseEntity<ApiResponse<PageResponse<IntegrationLogResponse>>> index(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(name = "event_type", required = false) String eventType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "15") int perPage
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                integrationService.listLogs(search, status, eventType, page, perPage)
        ));
    }
}
