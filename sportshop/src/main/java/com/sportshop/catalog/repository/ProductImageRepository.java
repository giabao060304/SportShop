package com.sportshop.catalog.repository;

import com.sportshop.catalog.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByProductIdOrderBySortOrderAscIdAsc(Long productId);

    Optional<ProductImage> findByIdAndProductId(Long id, Long productId);

    long countByProductId(Long productId);

    @Query("SELECT i FROM ProductImage i WHERE i.productId IN :ids AND i.mainImage = true")
    List<ProductImage> findMainImages(@Param("ids") Collection<Long> ids);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE ProductImage i SET i.mainImage = false WHERE i.productId = :productId")
    void clearMain(@Param("productId") Long productId);
}