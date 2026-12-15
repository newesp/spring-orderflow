package com.orderflow.repository;

import com.orderflow.domain.entity.Order;
import com.orderflow.domain.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = "orderItems")
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithItemsById(@Param("id") UUID id);

    @EntityGraph(attributePaths = "orderItems")
    List<Order> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = "orderItems")
    List<Order> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(OrderStatus status);

    @Query("SELECT COALESCE(SUM(o.total), 0) FROM Order o WHERE o.status IN :statuses")
    long sumTotalByStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    @Query("""
            SELECT o.userId AS userId,
                   COUNT(o) AS ordersCount,
                   COALESCE(SUM(CASE WHEN o.status IN :revenueStatuses THEN o.total ELSE 0 END), 0) AS totalSpent
            FROM Order o
            WHERE o.userId IN :userIds
            GROUP BY o.userId
            """)
    List<CustomerOrderStats> findCustomerOrderStats(
            @Param("userIds") Collection<UUID> userIds,
            @Param("revenueStatuses") Collection<OrderStatus> revenueStatuses
    );

    interface CustomerOrderStats {
        UUID getUserId();
        long getOrdersCount();
        long getTotalSpent();
    }
}
