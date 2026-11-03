
package com.sportshop.payment.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.entity.PaymentStatus;
import com.sportshop.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class VietQrService {

    private final OrderService orderService;

    @Value("${app.payment.bank.bin}")
    private String bankBin;

    @Value("${app.payment.bank.account}")
    private String accountNumber;

    @Value("${app.payment.bank.name}")
    private String accountName;

    public record VietQrResponse(
            Long orderId,
            String orderCode,
            String bankName,
            String accountNumber,
            String accountName,
            BigDecimal amount,
            String transferContent,
            String qrUrl,
            LocalDateTime expiresAt,
            String paymentStatus) {
    }

    public VietQrResponse generate(Long userId, Long orderId) {

        Order order = orderService.getOwnedEntity(orderId, userId);

        if (order.getPaymentMethod() != PaymentMethod.BANK_TRANSFER) {
            throw new BusinessException(
                    "Đơn hàng không sử dụng chuyển khoản ngân hàng");
        }

        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            throw new BusinessException("Đơn hàng đã thanh toán");
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessException("Đơn hàng không còn chờ thanh toán");
        }

        if (order.getExpiresAt() != null
                && !order.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BusinessException("Đơn hàng đã hết hạn thanh toán");
        }

        BigDecimal amount = order.getTotalAmount();

        if (amount == null
                || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > 0) {
            throw new BusinessException("Số tiền thanh toán không hợp lệ");
        }

        String transferContent = "SPORTSHOP" + order.getId();

        String qrUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png"
                        + "?amount=%s&addInfo=%s&accountName=%s",
                bankBin,
                accountNumber,
                amount.toBigIntegerExact(),
                encode(transferContent),
                encode(accountName));

        return new VietQrResponse(
                order.getId(),
                order.getOrderCode(),
                "TPBank",
                accountNumber,
                accountName,
                amount,
                transferContent,
                qrUrl,
                order.getExpiresAt(),
                order.getPaymentStatus().name());
    }

    private String encode(String value) {
        return URLEncoder.encode(
                value, StandardCharsets.UTF_8);
    }
}
