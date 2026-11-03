package com.sportshop.catalog.repository;

import com.sportshop.catalog.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    @Query("SELECT v FROM ProductVariant v JOIN FETCH v.product WHERE v.id IN :ids")
    List<ProductVariant> findAllWithProductByIdIn(@Param("ids") Collection<Long> ids);

    List<ProductVariant> findByProductIdOrderByIdAsc(Long productId);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);

    boolean existsByProductIdAndSizeAndColor(Long productId, String size, String color);

    boolean existsByProductIdAndSizeAndColorAndIdNot(Long productId, String size, String color, Long id);

    // Những sản phẩm (trong danh sách id) còn ít nhất 1 biến thể còn hàng
    @Query("""
                SELECT DISTINCT v.product.id FROM ProductVariant v
                WHERE v.product.id IN :ids AND v.active = true AND v.stockQuantity > 0
            """)
    List<Long> findInStockProductIds(@Param("ids") Collection<Long> ids);

    /**
     * Trừ kho khi bán: 1 câu SQL vừa kiểm tra vừa trừ. Trả 1 = được, 0 = không đủ
     * hàng.
     */
    @Modifying
    @Query("""
                UPDATE ProductVariant v
                SET v.stockQuantity = v.stockQuantity - :qty
                WHERE v.id = :id AND v.active = true AND v.stockQuantity >= :qty
            """)
    int decreaseStock(@Param("id") Long id, @Param("qty") int qty);

    @Modifying
    @Query("UPDATE ProductVariant v SET v.stockQuantity = v.stockQuantity + :qty WHERE v.id = :id")
    int increaseStock(@Param("id") Long id, @Param("qty") int qty);

    /**
     * Nhập/điều chỉnh kho (delta âm hoặc dương). Trả 0 nếu không có biến thể hoặc
     * kết quả sẽ âm.
     */
    @Modifying
    @Query("""
                UPDATE ProductVariant v SET v.stockQuantity = v.stockQuantity + :delta
                WHERE v.id = :id AND v.stockQuantity + :delta >= 0
            """)
    int addStock(@Param("id") Long id, @Param("delta") int delta);

    @Query("SELECT v.stockQuantity FROM ProductVariant v WHERE v.id = :id")
    int findStockById(@Param("id") Long id);
}