package com.orderflow.dto.integration;

import com.orderflow.domain.entity.IntegrationLog;

import java.time.OffsetDateTime;
import java.util.Map;

public record IntegrationLogResponse(
        Long id,
        String eventType,
        String referenceType,
        String referenceId,
        String target,
        String status,
        Map<String, Object> payload,
        Map<String, Object> response,
        String errorMessage,
        OffsetDateTime createdAt
) {
    public static IntegrationLogResponse from(IntegrationLog log) {
        return new IntegrationLogResponse(
                log.getId(),
                log.getEventType(),
                log.getReferenceType(),
                log.getReferenceId(),
                log.getTarget(),
                log.getStatus(),
                log.getPayload(),
                log.getResponse(),
                log.getErrorMessage(),
                log.getCreatedAt()
        );
    }
}
