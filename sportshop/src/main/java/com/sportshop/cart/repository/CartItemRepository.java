package com.sportshop.cart.repository;

import com.sportshop.cart.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByCartIdOrderByIdAsc(Long cartId);

    List<CartItem> findByCartIdAndVariantIdOrderByIdAsc(Long cartId, Long variantId);

    Optional<CartItem> findByIdAndCartId(Long id, Long cartId);

    @Modifying
    @Query("DELETE FROM CartItem i WHERE i.cartId = :cartId")
    void deleteByCartId(@Param("cartId") Long cartId);
}