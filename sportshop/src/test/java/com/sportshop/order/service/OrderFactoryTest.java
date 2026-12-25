package com.sportshop.order.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.setting.SettingService;
import com.sportshop.common.setting.ShippingPolicy;
import com.sportshop.order.dto.OrderDtos.PlaceOrderRequest;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.entity.PaymentStatus;
import com.sportshop.promotion.dto.CouponResult;
import com.sportshop.promotion.entity.Coupon;
import com.sportshop.user.dto.AddressDtos.AddressResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderFactoryTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-25T07:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
    private final SettingService settings = mock(SettingService.class);
    private final OrderFactory factory = new OrderFactory(clock, settings, new ShippingPolicy(settings));
    private final AddressResponse address = new AddressResponse(1L, "An", "0900000000", "A", "B", "C", "D", true);

    @Test
    void shippingUsesDiscountedSubtotalAndExpiryUsesInjectedClock() {
        when(settings.getMoney("FREE_SHIP_THRESHOLD", BigDecimal.valueOf(1_000_000)))
                .thenReturn(BigDecimal.valueOf(500_000));
        when(settings.getMoney("SHIPPING_FEE", BigDecimal.valueOf(30_000))).thenReturn(BigDecimal.valueOf(15_000));
        when(settings.getInt("PAYMENT_TIMEOUT_MINUTES", 30)).thenReturn(10);
        var request = new PlaceOrderRequest(1L, PaymentMethod.VNPAY, "SALE", null);
        var coupon = new CouponResult(Coupon.builder().id(2L).build(), BigDecimal.valueOf(20_000));

        Order order = factory.create(7L, request, address, BigDecimal.valueOf(510_000), coupon);

        assertThat(order.getTotalAmount()).isEqualByComparingTo("505000");
        assertThat(order.getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 12, 25, 14, 10));
        assertThat(order.isPaymentExpired(order.getExpiresAt())).isFalse();
        assertThat(order.isPaymentExpired(order.getExpiresAt().plusSeconds(1))).isTrue();
        assertThatThrownBy(() -> order.transitionTo(OrderStatus.CONFIRMED)).isInstanceOf(BusinessException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        order.markPaid();
        assertThat(order.isPaymentExpired(order.getExpiresAt().plusSeconds(1))).isFalse();
        order.transitionTo(OrderStatus.CONFIRMED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void refundRequiresPaidOrderInRefundableState() {
        Order order = Order.builder().status(OrderStatus.PENDING).paymentMethod(PaymentMethod.BANK_TRANSFER)
                .paymentStatus(PaymentStatus.PAID).build();
        assertThatThrownBy(order::markRefunded).isInstanceOf(BusinessException.class);
        order.transitionTo(OrderStatus.CANCELLED);
        order.markRefunded();
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThatThrownBy(order::markRefunded).isInstanceOf(BusinessException.class);
    }
}
