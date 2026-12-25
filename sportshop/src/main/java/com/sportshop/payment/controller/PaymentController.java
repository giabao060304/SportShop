package com.sportshop.payment.controller;

import com.sportshop.payment.dto.PaymentDtos.*;
import com.sportshop.payment.service.PaymentService;
import com.sportshop.payment.service.VietQrService;
import com.sportshop.user.security.CurrentUser;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final VietQrService vietQrService;

    @GetMapping("/{orderId}/vietqr")
    public VietQrResponse vietQr(
            @AuthenticationPrincipal CurrentUser me,
            @PathVariable Long orderId) {

        return vietQrService.generate(me.id(), orderId);
    }

    @PostMapping("/{orderId}/vnpay-url")
    public PaymentUrlResponse createUrl(
            @AuthenticationPrincipal CurrentUser me,
            @PathVariable Long orderId,
            HttpServletRequest request) {

        return paymentService.createVnPayUrl(
                me.id(),
                orderId,
                clientIp(request));
    }

    @GetMapping("/vnpay-ipn")
    public Map<String, String> ipn(
            @RequestParam Map<String, String> params) {

        PaymentService.ProcessResult result = paymentService.process(params);

        return Map.of(
                "RspCode", result.rspCode(),
                "Message", result.message());
    }

    @GetMapping("/vnpay-return")
    public PaymentResultResponse vnpayReturn(
            @RequestParam Map<String, String> params) {

        return paymentService.handleReturn(params);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");

        String ip = forwarded != null && !forwarded.isBlank()
                ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();

        return ip.contains(":") ? "127.0.0.1" : ip;
    }
}
