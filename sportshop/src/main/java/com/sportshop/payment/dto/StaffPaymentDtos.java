package com.sportshop.payment.dto;

import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.payment.entity.Payment;
import com.sportshop.payment.entity.TransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class StaffPaymentDtos {

    private StaffPaymentDtos() {
    }

    public record PaymentItem(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            TransactionStatus status, String transactionCode, LocalDateTime paidAt, LocalDateTime createdAt) {
        public static PaymentItem from(Payment p) {
            return new PaymentItem(p.getId(), p.getOrderId(), p.getMethod(), p.getAmount(), p.getStatus(),
                    p.getTransactionCode(), p.getPaidAt(), p.getCreatedAt());
        }
    }

    /** Chi tiết kèm dữ liệu cổng thanh toán trả về, để đối soát. */
    public record PaymentDetail(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            TransactionStatus status, String transactionCode, String gatewayResponse,
            LocalDateTime paidAt, LocalDateTime createdAt) {
        public static PaymentDetail from(Payment p) {
            return new PaymentDetail(p.getId(), p.getOrderId(), p.getMethod(), p.getAmount(), p.getStatus(),
                    p.getTransactionCode(), p.getGatewayResponse(), p.getPaidAt(), p.getCreatedAt());
        }
    }
}