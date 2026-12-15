package com.orderflow.service;

import com.orderflow.config.AppProperties;
import com.orderflow.domain.entity.IntegrationLog;
import com.orderflow.dto.common.PageResponse;
import com.orderflow.dto.integration.IntegrationLogResponse;
import com.orderflow.repository.IntegrationLogRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class IntegrationService {

    private static final Logger log = LoggerFactory.getLogger(IntegrationService.class);

    private final IntegrationLogRepository integrationLogRepository;
    private final RestClient webhookRestClient;
    private final AppProperties properties;
    private final TransactionTemplate requiresNewTx;

    public IntegrationService(
            IntegrationLogRepository integrationLogRepository,
            RestClient webhookRestClient,
            AppProperties properties,
            PlatformTransactionManager transactionManager
    ) {
        this.integrationLogRepository = integrationLogRepository;
        this.webhookRestClient = webhookRestClient;
        this.properties = properties;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public IntegrationLog recordLog(
            String eventType,
            String referenceType,
            String referenceId,
            String target,
            String status,
            Map<String, Object> payload,
            Map<String, Object> response,
            String errorMessage
    ) {
        return requiresNewTx.execute(txStatus -> {
            IntegrationLog entry = new IntegrationLog();
            entry.setEventType(eventType);
            entry.setReferenceType(referenceType);
            entry.setReferenceId(referenceId);
            entry.setTarget(target != null ? target : "system");
            entry.setStatus(status != null ? status : "success");
            entry.setPayload(payload);
            entry.setResponse(response);
            entry.setErrorMessage(errorMessage);
            return integrationLogRepository.save(entry);
        });
    }

    public void handleOrderStatusChanged(String orderId, String fromStatus, String toStatus, int total) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("order_id", orderId);
        payload.put("from_status", fromStatus);
        payload.put("to_status", toStatus);
        payload.put("total", total);
        payload.put("timestamp", OffsetDateTime.now().toString());

        recordLog("order.status_changed", "order", orderId, "internal-audit", "success", payload, null, null);

        String webhookUrl = properties.webhook() != null ? properties.webhook().url() : null;
        if (webhookUrl == null || webhookUrl.isBlank()) {
            return;
        }

        try {
            Map<String, Object> body = Map.of(
                    "event", "order.status_changed",
                    "data", payload
            );
            ResponseEntity<String> res = webhookRestClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);

            Map<String, Object> responseMap = Map.of("status_code", res.getStatusCode().value());
            if (res.getStatusCode().is2xxSuccessful()) {
                recordLog("webhook.dispatched", "order", orderId, webhookUrl, "success", payload, responseMap, null);
            } else {
                recordLog("webhook.failed", "order", orderId, webhookUrl, "failed", payload, responseMap,
                        "HTTP error status: " + res.getStatusCode().value());
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch webhook to {}: {}", webhookUrl, ex.getMessage());
            recordLog("webhook.failed", "order", orderId, webhookUrl, "failed", payload, null, ex.getMessage());
        }
    }

    public void handleProductUpdated(String productId, Map<String, Object> changes) {
        if (changes == null || changes.isEmpty()) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("product_id", productId);
        payload.put("changes", changes);
        payload.put("timestamp", OffsetDateTime.now().toString());

        try {
            recordLog("product.updated", "product", productId, "internal-audit", "success", payload, null, null);
        } catch (Exception ex) {
            log.error("Failed to log product update for {}: {}", productId, ex.getMessage());
        }
    }

    public PageResponse<IntegrationLogResponse> listLogs(
            String search,
            String status,
            String eventType,
            int page,
            int perPage
    ) {
        Specification<IntegrationLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("referenceId")), pattern),
                        cb.like(cb.lower(root.get("target")), pattern),
                        cb.like(cb.lower(root.get("eventType")), pattern)
                ));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status.trim()));
            }
            if (eventType != null && !eventType.isBlank()) {
                predicates.add(cb.equal(root.get("eventType"), eventType.trim()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page - 1),
                clampPerPage(perPage),
                Sort.by(Sort.Direction.DESC, "createdAt", "id")
        );

        Page<IntegrationLogResponse> result = integrationLogRepository.findAll(spec, pageable)
                .map(IntegrationLogResponse::from);
        return PageResponse.from(result);
    }

    private int clampPerPage(int perPage) {
        return Math.min(Math.max(perPage, 1), 100);
    }
}
