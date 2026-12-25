package com.sportshop.payment.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.service.OrderQueryService;
import com.sportshop.payment.dto.PaymentDtos.VietQrResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(BankProperties.class)
public class VietQrService {

    private final OrderQueryService orderQueries;
    private final BankProperties bank;

    @Transactional(readOnly = true)
    public VietQrResponse generate(Long userId, Long orderId) {
        Order order = orderQueries.getOwnedEntity(orderId, userId);
        if (order.getPaymentMethod() != PaymentMethod.BANK_TRANSFER) {
            throw new BusinessException("Đơn hàng không sử dụng chuyển khoản ngân hàng");
        }
        BigDecimal amount = order.getTotalAmount();
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0) {
            throw new BusinessException("Số tiền thanh toán không hợp lệ");
        }

        String content = "SPORTSHOP" + order.getId();
        String qrUrl = "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%s&addInfo=%s&accountName=%s"
                .formatted(bank.bin(), bank.account(), amount.toBigIntegerExact(),
                        URLEncoder.encode(content, StandardCharsets.UTF_8),
                        URLEncoder.encode(bank.name(), StandardCharsets.UTF_8));
        return new VietQrResponse(order.getId(), amount, bank.bin(), bank.account(), bank.name(),
                content, qrUrl, order.getPaymentStatus().name());
    }
}
