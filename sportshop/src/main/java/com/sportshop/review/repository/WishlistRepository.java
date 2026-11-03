package com.sportshop.review.repository;

import com.sportshop.review.entity.Wishlist;
import com.sportshop.review.entity.WishlistId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WishlistRepository extends JpaRepository<Wishlist, WishlistId> {
    Page<Wishlist> findByIdUserId(Long userId, Pageable pageable);
}