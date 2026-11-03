package com.sportshop.review.controller;

import com.sportshop.catalog.dto.CatalogDtos.ProductSummary;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.review.service.WishlistService;
import com.sportshop.user.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    @GetMapping
    public PageResponse<ProductSummary> list(@AuthenticationPrincipal CurrentUser me,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return wishlistService.list(me.id(), page, size);
    }

    @PostMapping("/{productId}")
    public ResponseEntity<Void> add(@AuthenticationPrincipal CurrentUser me, @PathVariable Long productId) {
        wishlistService.add(me.id(), productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal CurrentUser me, @PathVariable Long productId) {
        wishlistService.remove(me.id(), productId);
        return ResponseEntity.noContent().build();
    }
}