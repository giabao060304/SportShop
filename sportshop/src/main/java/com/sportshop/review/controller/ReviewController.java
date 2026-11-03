package com.sportshop.review.controller;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.review.dto.ReviewDtos.*;
import com.sportshop.review.service.ReviewService;
import com.sportshop.user.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping("/api/products/{productId}/reviews") // công khai
    public PageResponse<ReviewResponse> list(@PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviewService.list(productId, page, size);
    }

    @PostMapping("/api/reviews") // cần đăng nhập
    public ResponseEntity<ReviewResponse> create(@AuthenticationPrincipal CurrentUser me,
            @Valid @RequestBody CreateReviewRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.create(me.id(), req));
    }

    @DeleteMapping("/api/staff/reviews/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        reviewService.delete(id);
        return ResponseEntity.noContent().build();
    }
}