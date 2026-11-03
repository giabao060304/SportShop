package com.sportshop.payment.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.payment.dto.StaffPaymentDtos.*;
import com.sportshop.payment.entity.TransactionStatus;
import com.sportshop.payment.service.PaymentQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** /api/staff/** đã được SecurityConfig giới hạn cho STAFF và ADMIN. */
@RestController
@RequestMapping("/api/staff/payments")
@RequiredArgsConstructor
public class StaffPaymentController {

    private final PaymentQueryService paymentQueryService;

    // GET /api/staff/payments?orderId=5&status=SUCCESS&page=0&size=10
    @GetMapping
    public PageResponse<PaymentItem> list(@RequestParam(required = false) Long orderId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return paymentQueryService.search(orderId, status, page, size);
    }

    @GetMapping("/{id}")
    public PaymentDetail detail(@PathVariable Long id) {
        return paymentQueryService.get(id);
    }
}