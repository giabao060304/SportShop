package com.sportshop.payment.dto;

import java.time.LocalDateTime;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record PaymentUrlResponse(String paymentUrl, LocalDateTime expiresAt) {
    }

    public record PaymentResultResponse(boolean success, Long orderId, String message) {
    }
}