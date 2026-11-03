package com.sportshop.order.repository;

import com.sportshop.order.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdAndUserId(Long id, Long userId);

    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatus(Long userId, OrderStatus status, Pageable pageable);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    // Khóa dòng đơn khi đổi trạng thái: tránh "hủy đơn" và "thanh toán xong" chạy
    // chồng lên nhau
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Query("""
                SELECT o.id FROM Order o
                WHERE o.status = :status AND o.paymentMethod = :method
                  AND o.paymentStatus = :payStatus AND o.expiresAt < :now
                ORDER BY o.id
            """)
    List<Long> findExpiredIds(@Param("status") OrderStatus status,
            @Param("method") PaymentMethod method,
            @Param("payStatus") PaymentStatus payStatus,
            @Param("now") LocalDateTime now,
            Pageable pageable);
}