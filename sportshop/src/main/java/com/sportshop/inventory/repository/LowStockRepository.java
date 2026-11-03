package com.sportshop.inventory.repository;

import com.sportshop.catalog.entity.ProductVariant;
import com.sportshop.inventory.dto.LowStockItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Repository chỉ để đọc: danh sách biến thể sắp hết hàng. */
public interface LowStockRepository extends Repository<ProductVariant, Long> {

    @Query("""
                SELECT new com.sportshop.inventory.dto.LowStockItem(v.id, v.sku, p.name, v.size, v.color, v.stockQuantity)
                FROM ProductVariant v JOIN v.product p
                WHERE v.active = true AND p.active = true AND v.stockQuantity <= :threshold
                ORDER BY v.stockQuantity ASC, v.id ASC
            """)
    List<LowStockItem> findLowStock(@Param("threshold") int threshold, Pageable pageable);
}