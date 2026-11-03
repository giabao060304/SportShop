
package com.sportshop.review.repository;

import com.sportshop.review.entity.ReviewMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewMediaRepository
        extends JpaRepository<ReviewMedia, Long> {

    List<ReviewMedia> findByReviewIdOrderBySortOrderAsc(
            Long reviewId);

    List<ReviewMedia> findByReviewIdInOrderBySortOrderAsc(
            List<Long> reviewIds);
}
