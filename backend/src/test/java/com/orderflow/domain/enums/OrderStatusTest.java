package com.orderflow.domain.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStatusTest {

    @Test
    void allowsValidDirectionalTransitions() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.PROCESSING)).isTrue();
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.RECEIVED.canTransitionTo(OrderStatus.COMPLETED)).isTrue();
    }

    @Test
    void blocksIllegalAndRollbackTransitions() {
        // processing -> received is storefront customer action, not admin action
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.RECEIVED)).isFalse();
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.COMPLETED)).isFalse();
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.COMPLETED)).isFalse();

        // Terminal states cannot transition anywhere else
        assertThat(OrderStatus.COMPLETED.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
        assertThat(OrderStatus.COMPLETED.canTransitionTo(OrderStatus.PENDING)).isFalse();
        assertThat(OrderStatus.CANCELLED.canTransitionTo(OrderStatus.PENDING)).isFalse();
    }

    @Test
    void sameStatusTransitionIsIdempotent() {
        for (OrderStatus status : OrderStatus.values()) {
            assertThat(status.canTransitionTo(status)).isTrue();
        }
    }

    @Test
    void rejectsUnknownStatusString() {
        assertThatThrownBy(() -> OrderStatus.fromValue("shipped"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown order status");
    }
}
