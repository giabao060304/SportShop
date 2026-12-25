package com.sportshop.order.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.order.dto.OrderDtos.*;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.service.OrderQueryService;
import com.sportshop.order.service.OrderService;
import com.sportshop.order.service.OrderStatusService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderQueryService queries;
    private final OrderStatusService orderStatusService;

    @PostMapping
    public ResponseEntity<OrderResponse> place(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody PlaceOrderRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.placeOrder(me.id(), req));
    }

    // GET /api/orders?status=PENDING&page=0&size=10
    @GetMapping
    public PageResponse<OrderSummary> mine(@AuthenticationPrincipal CurrentUser me,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return queries.listMine(me.id(), status, page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse detail(@AuthenticationPrincipal CurrentUser me, @PathVariable Long id) {
        return queries.getMine(me.id(), id);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(@AuthenticationPrincipal CurrentUser me, @PathVariable Long id) {
        orderStatusService.cancelByCustomer(id, me.id());
        return ResponseEntity.noContent().build();
    }
}
