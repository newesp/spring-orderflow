package com.orderflow.domain.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Directional order lifecycle state machine.
 *
 * Allowed admin transitions:
 * - pending    -> processing | cancelled
 * - processing -> cancelled
 * - received   -> completed
 * - completed  -> (terminal)
 * - cancelled  -> (terminal)
 *
 * Note: processing -> received is performed by the customer on Storefront, not by Admin.
 */
public enum OrderStatus {
    PENDING("pending"),
    PROCESSING("processing"),
    RECEIVED("received"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    private final String value;

    OrderStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public Set<OrderStatus> allowedNextStatuses() {
        return switch (this) {
            case PENDING -> EnumSet.of(PROCESSING, CANCELLED);
            case PROCESSING -> EnumSet.of(CANCELLED);
            case RECEIVED -> EnumSet.of(COMPLETED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public List<String> allowedNextStatusValues() {
        return allowedNextStatuses().stream().map(OrderStatus::getValue).toList();
    }

    public boolean canTransitionTo(OrderStatus target) {
        if (this == target) {
            return true;
        }
        return allowedNextStatuses().contains(target);
    }

    @JsonCreator
    public static OrderStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Order status must not be blank");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (OrderStatus status : values()) {
            if (status.value.equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown order status: " + raw);
    }
}
