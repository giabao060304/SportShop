package com.sportshop.promotion.dto;

import com.sportshop.promotion.entity.Coupon;

import java.math.BigDecimal;

/** Kết quả kiểm tra mã: mã hợp lệ và số tiền được giảm. Module order dùng. */
public record CouponResult(Coupon coupon, BigDecimal discount) {
}