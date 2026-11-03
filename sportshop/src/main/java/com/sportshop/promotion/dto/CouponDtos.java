package com.sportshop.promotion.dto;

import com.sportshop.promotion.entity.Coupon;
import com.sportshop.promotion.entity.DiscountType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class CouponDtos {

    private CouponDtos() {
    }

    public record CouponRequest(
            @NotBlank(message = "Mã không được trống") @Size(max = 30) @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã chỉ gồm chữ, số, _ và -") String code,
            @NotNull(message = "Chọn loại giảm giá") DiscountType discountType,
            @NotNull @Positive(message = "Giá trị giảm phải lớn hơn 0") BigDecimal discountValue,
            @PositiveOrZero BigDecimal maxDiscount,
            @NotNull @PositiveOrZero BigDecimal minOrderAmount,
            @Positive Integer usageLimit,
            @NotNull @Min(1) Integer perUserLimit,
            @NotNull LocalDateTime startDate,
            @NotNull LocalDateTime endDate,
            boolean active) {
    }

    public record CouponResponse(Long id, String code, DiscountType discountType, BigDecimal discountValue,
            BigDecimal maxDiscount, BigDecimal minOrderAmount, Integer usageLimit,
            int usedCount, int perUserLimit, LocalDateTime startDate,
            LocalDateTime endDate, boolean active) {
        public static CouponResponse from(Coupon c) {
            return new CouponResponse(c.getId(), c.getCode(), c.getDiscountType(), c.getDiscountValue(),
                    c.getMaxDiscount(), c.getMinOrderAmount(), c.getUsageLimit(), c.getUsedCount(),
                    c.getPerUserLimit(), c.getStartDate(), c.getEndDate(), c.isActive());
        }
    }

    public record ActiveRequest(boolean active) {
    }

    public record ValidateRequest(
            @NotBlank(message = "Nhập mã giảm giá") String code,
            @NotNull @Positive(message = "Tiền hàng phải lớn hơn 0") BigDecimal subtotal) {
    }

    public record ValidateResponse(String code, BigDecimal discountAmount, BigDecimal finalAmount) {
    }
}