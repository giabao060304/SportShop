package com.sportshop.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record VietQrResponse(Long orderId, BigDecimal amount, String bankBin, String bankAccount,
            String bankName, String transferContent, String qrUrl, String paymentStatus) {
    }

    public record PaymentUrlResponse(String paymentUrl, LocalDateTime expiresAt) {
    }

    public record PaymentResultResponse(boolean success, Long orderId, String message) {
    }
}
