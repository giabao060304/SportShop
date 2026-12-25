package com.sportshop.order.entity;

import com.sportshop.common.exception.BusinessException;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_code", nullable = false, unique = true, length = 20)
    private String orderCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Địa chỉ giao SAO CHÉP vào đơn: khách sửa sổ địa chỉ sau này không đổi đơn cũ
    @Column(name = "receiver_name", nullable = false, length = 100)
    private String receiverName;

    @Column(name = "receiver_phone", nullable = false, length = 15)
    private String receiverPhone;

    @Column(name = "shipping_address", nullable = false, length = 400)
    private String shippingAddress;

    @Column(nullable = false, precision = 12, scale = 0)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 0)
    private BigDecimal discountAmount;

    @Column(name = "shipping_fee", nullable = false, precision = 12, scale = 0)
    private BigDecimal shippingFee;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 0)
    private BigDecimal totalAmount;

    @Column(name = "coupon_id")
    private Long couponId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Setter(AccessLevel.NONE)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 20)
    @Setter(AccessLevel.NONE)
    private PaymentStatus paymentStatus;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt; // hạn thanh toán online

    @Column(length = 255)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    public void addItem(OrderItem item) {
        item.setOrder(this);
        items.add(item);
    }

    public void transitionTo(OrderStatus target) {
        if (target == OrderStatus.CONFIRMED && paymentMethod.requiresPrepayment()
                && paymentStatus != PaymentStatus.PAID) {
            throw new BusinessException("Đơn thanh toán online chưa được thanh toán");
        }
        if (!status.canTransitionTo(target)) {
            throw new BusinessException("Không thể chuyển đơn từ " + status + " sang " + target);
        }
        status = target;
        if (target == OrderStatus.COMPLETED && paymentMethod == PaymentMethod.COD) {
            paymentStatus = PaymentStatus.PAID;
        }
    }

    public boolean isPaymentExpired(LocalDateTime now) {
        return status == OrderStatus.PENDING && paymentMethod.requiresPrepayment()
                && paymentStatus == PaymentStatus.UNPAID && expiresAt != null && expiresAt.isBefore(now);
    }

    public void markPaid() {
        paymentStatus = PaymentStatus.PAID;
    }

    public void markRefunded() {
        boolean refundable = status == OrderStatus.CANCELLED || status == OrderStatus.DELIVERY_FAILED
                || status == OrderStatus.RETURNED;
        if (!refundable || paymentStatus != PaymentStatus.PAID) {
            throw new BusinessException("Chỉ hoàn tiền cho đơn đã hủy, giao thất bại hoặc đã trả hàng và đã thanh toán");
        }
        paymentStatus = PaymentStatus.REFUNDED;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null)
            createdAt = LocalDateTime.now();
    }
}
