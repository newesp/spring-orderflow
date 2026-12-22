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

    @Query("SELECT o.id FROM Order o ORDER BY o.createdAt DESC")
    List<UUID> findRecentOrderIds(Pageable pageable);

    @EntityGraph(attributePaths = "orderItems")
    @Query("SELECT o FROM Order o WHERE o.id IN :ids ORDER BY o.createdAt DESC")
    List<Order> findWithItemsByIdInOrderByCreatedAtDesc(@Param("ids") Collection<UUID> ids);

    @Query("""
            SELECT COUNT(o) AS totalOrders,
                   COALESCE(SUM(CASE WHEN o.status = :pending THEN 1L ELSE 0L END), 0L) AS pendingOrders,
                   COALESCE(SUM(CASE WHEN o.status = :processing THEN 1L ELSE 0L END), 0L) AS processingOrders,
                   COALESCE(SUM(CASE WHEN o.status = :received THEN 1L ELSE 0L END), 0L) AS receivedOrders,
                   COALESCE(SUM(CASE WHEN o.status = :completed THEN 1L ELSE 0L END), 0L) AS completedOrders,
                   COALESCE(SUM(CASE WHEN o.status = :cancelled THEN 1L ELSE 0L END), 0L) AS cancelledOrders,
                   COALESCE(SUM(CASE WHEN o.status IN :revenueStatuses THEN o.total ELSE 0L END), 0L) AS totalRevenue
            FROM Order o
            """)
    OrderDashboardStats fetchDashboardStats(
            @Param("pending") OrderStatus pending,
            @Param("processing") OrderStatus processing,
            @Param("received") OrderStatus received,
            @Param("completed") OrderStatus completed,
            @Param("cancelled") OrderStatus cancelled,
            @Param("revenueStatuses") Collection<OrderStatus> revenueStatuses
    );

    interface OrderDashboardStats {
        long getTotalOrders();
        long getPendingOrders();
        long getProcessingOrders();
        long getReceivedOrders();
        long getCompletedOrders();
        long getCancelledOrders();
        long getTotalRevenue();
    }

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
