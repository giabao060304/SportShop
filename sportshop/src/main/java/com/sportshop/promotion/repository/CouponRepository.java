package com.sportshop.promotion.repository;

import com.sportshop.promotion.entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    Optional<Coupon> findByCode(String code);

    boolean existsByCode(String code);

    // Tăng lượt dùng NGUYÊN TỬ: chỉ tăng khi còn lượt. Trả 0 nghĩa là vừa có người
    // khác dùng hết lượt cuối.
    @Modifying
    @Query("""
                UPDATE Coupon c SET c.usedCount = c.usedCount + 1
                WHERE c.id = :id AND (c.usageLimit IS NULL OR c.usedCount < c.usageLimit)
            """)
    int increaseUsed(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Coupon c SET c.usedCount = c.usedCount - 1 WHERE c.id = :id AND c.usedCount > 0")
    int decreaseUsed(@Param("id") Long id);
}