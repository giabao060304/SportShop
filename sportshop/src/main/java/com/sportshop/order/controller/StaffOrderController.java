package com.sportshop.order.controller;

import com.sportshop.payment.service.BankTransferConfirmationService;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.order.dto.OrderDtos.*;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.service.OrderQueryService;
import com.sportshop.order.service.OrderStatusService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/orders")
@RequiredArgsConstructor
public class StaffOrderController {

    private final OrderQueryService orderQueries;
    private final OrderStatusService orderStatusService;
    private final BankTransferConfirmationService bankTransferConfirmationService;

    public record ConfirmBankTransferRequest(
            String transactionCode) {
    }

    @PutMapping("/{id}/confirm-bank-transfer")
    public OrderResponse confirmBankTransfer(
            @AuthenticationPrincipal CurrentUser staff,
            @PathVariable Long id,
            @RequestBody ConfirmBankTransferRequest request) {

        return bankTransferConfirmationService.confirm(
                id,
                staff.id(),
                request.transactionCode());
    }

    @GetMapping
    public PageResponse<OrderSummary> list(@RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return orderQueries.listAll(status, page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse detail(@PathVariable Long id) {
        return orderQueries.getById(id);
    }

    @PutMapping("/{id}/status")
    public OrderResponse changeStatus(@AuthenticationPrincipal CurrentUser staff, @PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest req) {
        return orderStatusService.changeStatus(id, req.status(), staff.id(), req.note());
    }

    @PutMapping("/{id}/refunded")
    public OrderResponse refunded(@AuthenticationPrincipal CurrentUser staff, @PathVariable Long id) {
        return orderStatusService.markRefunded(id, staff.id());
    }
}
