package com.sportshop.order.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import com.sportshop.order.entity.OrderStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.sportshop.order.entity.OrderStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {
    @Query("SELECT MAX(h.changedAt) FROM OrderStatusHistory h WHERE h.orderId = :orderId AND h.toStatus = :status")
    Optional<LocalDateTime> findLastChangedAt(@Param("orderId") Long orderId, @Param("status") OrderStatus status);
}