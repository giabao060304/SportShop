package com.sportshop.order.repository;

import com.sportshop.order.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    // Tìm kèm userId: khách không đánh giá được hàng của đơn người khác
    @Query("SELECT i FROM OrderItem i JOIN FETCH i.order o WHERE i.id = :id AND o.userId = :userId")
    Optional<OrderItem> findOwnedWithOrder(@Param("id") Long id, @Param("userId") Long userId);
}