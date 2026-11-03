package com.sportshop.review.repository;

import com.sportshop.review.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Page<Review> findByProductId(Long productId, Pageable pageable);

    boolean existsByOrderItemId(Long orderItemId);

    @Query("SELECT AVG(r.rating) AS average, COUNT(r) AS total FROM Review r WHERE r.productId = :productId")
    RatingStats stats(@Param("productId") Long productId);

    interface RatingStats {
        Double getAverage(); // null nếu chưa có đánh giá nào

        Long getTotal();
    }
}