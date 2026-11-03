package com.sportshop.order.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.order.dto.ReturnDtos.*;
import com.sportshop.order.entity.ReturnStatus;
import com.sportshop.order.service.ReturnService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReturnController {

    private final ReturnService returnService;

    // ----- Khách -----
    // POST /api/orders/5/return-request (multipart: reason, images[])
    @PostMapping(path = "/orders/{orderId}/return-request", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReturnRequestResponse> create(@AuthenticationPrincipal CurrentUser me,
            @PathVariable Long orderId,
            @RequestParam(name = "reason", required = false) String reason,
            @RequestParam(name = "images", required = false) List<MultipartFile> images) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(returnService.create(me.id(), orderId, reason, images));
    }

    @GetMapping("/orders/{orderId}/return-request")
    public ReturnRequestResponse mine(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId) {
        return returnService.getMine(me.id(), orderId);
    }

    // ----- Nhân viên (đã được /api/staff/** giới hạn cho STAFF, ADMIN) -----
    @GetMapping("/staff/return-requests")
    public PageResponse<ReturnRequestResponse> list(@RequestParam(required = false) ReturnStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return returnService.list(status, page, size);
    }

    @GetMapping("/staff/return-requests/{id}")
    public ReturnRequestResponse detail(@PathVariable Long id) {
        return returnService.get(id);
    }

    @PutMapping("/staff/return-requests/{id}/approve")
    public ReturnRequestResponse approve(@AuthenticationPrincipal CurrentUser staff, @PathVariable Long id,
            @Valid @RequestBody(required = false) DecisionRequest req) {
        return returnService.approve(id, staff.id(), req == null ? null : req.note());
    }

    @PutMapping("/staff/return-requests/{id}/reject")
    public ReturnRequestResponse reject(@AuthenticationPrincipal CurrentUser staff, @PathVariable Long id,
            @Valid @RequestBody(required = false) DecisionRequest req) {
        return returnService.reject(id, staff.id(), req == null ? null : req.note());
    }
}