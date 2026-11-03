package com.sportshop.promotion.service;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.promotion.dto.CouponDtos.*;
import com.sportshop.promotion.dto.CouponResult;
import com.sportshop.promotion.entity.Coupon;
import com.sportshop.promotion.entity.CouponUsage;
import com.sportshop.promotion.entity.DiscountType;
import com.sportshop.promotion.repository.CouponRepository;
import com.sportshop.promotion.repository.CouponUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponRepository couponRepository;
    private final CouponUsageRepository usageRepository;

    // ================= Cho khách / module order =================

    /** Kiểm tra mã và tính số tiền giảm. Chưa ghi gì vào DB. */
    @Transactional(readOnly = true)
    public CouponResult validate(String rawCode, Long userId, BigDecimal subtotal) {
        Coupon c = couponRepository.findByCode(rawCode.trim().toUpperCase())
                .orElseThrow(() -> new BusinessException("Mã giảm giá không tồn tại"));

        LocalDateTime now = LocalDateTime.now();
        if (!c.isActive() || now.isBefore(c.getStartDate()) || now.isAfter(c.getEndDate())) {
            throw new BusinessException("Mã giảm giá không còn hiệu lực");
        }
        if (subtotal.compareTo(c.getMinOrderAmount()) < 0) {
            throw new BusinessException("Đơn hàng cần tối thiểu " + c.getMinOrderAmount().toPlainString()
                    + "đ để dùng mã này");
        }
        if (c.getUsageLimit() != null && c.getUsedCount() >= c.getUsageLimit()) {
            throw new BusinessException("Mã giảm giá đã hết lượt sử dụng");
        }
        if (usageRepository.countByCouponIdAndUserId(c.getId(), userId) >= c.getPerUserLimit()) {
            throw new BusinessException("Bạn đã dùng hết số lần cho mã này");
        }
        return new CouponResult(c, calculate(c, subtotal));
    }

    /** Ghi nhận đã dùng. Gọi trong cùng transaction với việc tạo đơn. */
    @Transactional
    public void consume(Coupon coupon, Long userId, Long orderId, BigDecimal discount) {
        if (couponRepository.increaseUsed(coupon.getId()) == 0) {
            throw new ConflictException("Mã giảm giá vừa hết lượt sử dụng"); // rollback cả đơn
        }
        usageRepository.save(CouponUsage.builder()
                .couponId(coupon.getId()).userId(userId).orderId(orderId).discountAmount(discount).build());
    }

    /** Hủy đơn thì trả lại lượt dùng. Đơn không dùng mã thì không làm gì. */
    @Transactional
    public void release(Long orderId) {
        usageRepository.findByOrderId(orderId).ifPresent(u -> {
            couponRepository.decreaseUsed(u.getCouponId());
            usageRepository.delete(u);
        });
    }

    private BigDecimal calculate(Coupon c, BigDecimal subtotal) {
        BigDecimal discount;
        if (c.getDiscountType() == DiscountType.PERCENT) {
            discount = subtotal.multiply(c.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
            if (c.getMaxDiscount() != null)
                discount = discount.min(c.getMaxDiscount());
        } else {
            discount = c.getDiscountValue();
        }
        return discount.min(subtotal); // không giảm quá tiền hàng
    }

    @Transactional(readOnly = true)
    public ValidateResponse preview(Long userId, ValidateRequest req) {
        CouponResult r = validate(req.code(), userId, req.subtotal());
        return new ValidateResponse(r.coupon().getCode(), r.discount(), req.subtotal().subtract(r.discount()));
    }

    // ================= Cho admin =================

    @Transactional(readOnly = true)
    public PageResponse<CouponResponse> list(int page, int size) {
        var pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("id").descending());
        return PageResponse.from(couponRepository.findAll(pageable).map(CouponResponse::from));
    }

    @Transactional
    public CouponResponse create(CouponRequest req) {
        String code = req.code().trim().toUpperCase();
        if (couponRepository.existsByCode(code))
            throw new ConflictException("Mã giảm giá đã tồn tại");
        checkRules(req);

        Coupon c = Coupon.builder().code(code).usedCount(0).build();
        apply(c, req);
        return CouponResponse.from(couponRepository.save(c));
    }

    @Transactional
    public CouponResponse update(Long id, CouponRequest req) {
        Coupon c = findOrThrow(id);
        checkRules(req);
        apply(c, req); // không đổi code và used_count
        return CouponResponse.from(c);
    }

    @Transactional
    public CouponResponse setActive(Long id, boolean active) {
        Coupon c = findOrThrow(id);
        c.setActive(active);
        return CouponResponse.from(c);
    }

    private Coupon findOrThrow(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mã giảm giá id = " + id));
    }

    private void checkRules(CouponRequest req) {
        if (req.discountType() == DiscountType.PERCENT && req.discountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Giảm theo phần trăm không được quá 100");
        }
        if (!req.endDate().isAfter(req.startDate())) {
            throw new BusinessException("Ngày kết thúc phải sau ngày bắt đầu");
        }
    }

    private void apply(Coupon c, CouponRequest req) {
        c.setDiscountType(req.discountType());
        c.setDiscountValue(req.discountValue());
        c.setMaxDiscount(req.maxDiscount());
        c.setMinOrderAmount(req.minOrderAmount());
        c.setUsageLimit(req.usageLimit());
        c.setPerUserLimit(req.perUserLimit());
        c.setStartDate(req.startDate());
        c.setEndDate(req.endDate());
        c.setActive(req.active());
    }
}