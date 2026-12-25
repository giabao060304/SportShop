package com.sportshop.order.service;

import com.sportshop.common.setting.SettingService;
import com.sportshop.common.setting.ShippingPolicy;
import com.sportshop.order.dto.OrderDtos.PlaceOrderRequest;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.entity.PaymentStatus;
import com.sportshop.promotion.dto.CouponResult;
import com.sportshop.user.dto.AddressDtos.AddressResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
class OrderFactory {

    private static final DateTimeFormatter CODE_TIME = DateTimeFormatter.ofPattern("yyMMddHHmmss");
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final SettingService settings;
    private final ShippingPolicy shipping;

    Order create(Long userId, PlaceOrderRequest req, AddressResponse address, BigDecimal subtotal, CouponResult coupon) {
        BigDecimal discount = coupon == null ? BigDecimal.ZERO : coupon.discount();
        BigDecimal goods = subtotal.subtract(discount).max(BigDecimal.ZERO);
        BigDecimal fee = shipping.feeFor(goods);

        LocalDateTime now = LocalDateTime.now(clock);
        // VietQR chờ đối soát thủ công, chỉ VNPay có thời hạn thanh toán.
        LocalDateTime expiresAt = req.paymentMethod() == PaymentMethod.VNPAY
                ? now.plusMinutes(settings.getInt("PAYMENT_TIMEOUT_MINUTES", 30)) : null;

        return Order.builder()
                .orderCode("DH" + now.format(CODE_TIME) + "%03d".formatted(random.nextInt(1000)))
                .userId(userId)
                .receiverName(address.receiverName())
                .receiverPhone(address.phone())
                .shippingAddress(String.join(", ", address.street(), address.ward(), address.district(), address.province()))
                .subtotal(subtotal)
                .discountAmount(discount)
                .shippingFee(fee)
                .totalAmount(goods.add(fee))
                .couponId(coupon == null ? null : coupon.coupon().getId())
                .status(OrderStatus.PENDING)
                .paymentMethod(req.paymentMethod())
                .paymentStatus(PaymentStatus.UNPAID)
                .expiresAt(expiresAt)
                .note(req.note())
                .build();
    }
}
