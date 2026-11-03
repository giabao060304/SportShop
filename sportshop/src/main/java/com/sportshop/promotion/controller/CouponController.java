package com.sportshop.promotion.controller;

import com.sportshop.promotion.dto.CouponDtos.*;
import com.sportshop.promotion.service.CouponService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @PostMapping("/validate")
    public ValidateResponse validate(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody ValidateRequest req) {
        return couponService.preview(me.id(), req);
    }
}