package com.sportshop.cart.controller;

import com.sportshop.cart.dto.CartDtos.*;
import com.sportshop.cart.service.CartService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal CurrentUser me) {
        return cartService.getCart(me.id());
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal CurrentUser me, @Valid @RequestBody AddItemRequest req) {
        return cartService.addItem(me.id(), req);
    }

    @PutMapping("/items/{itemId}")
    public CartResponse update(@AuthenticationPrincipal CurrentUser me, @PathVariable Long itemId,
            @Valid @RequestBody UpdateItemRequest req) {
        return cartService.updateItem(me.id(), itemId, req);
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse remove(@AuthenticationPrincipal CurrentUser me, @PathVariable Long itemId) {
        return cartService.removeItem(me.id(), itemId);
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal CurrentUser me) {
        cartService.clear(me.id());
        return ResponseEntity.noContent().build();
    }
}