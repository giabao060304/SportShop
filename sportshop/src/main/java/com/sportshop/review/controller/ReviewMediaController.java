package com.sportshop.review.controller;

import com.sportshop.review.service.ReviewCloudinaryService;
import com.sportshop.review.service.ReviewCloudinaryService.UploadedReviewMedia;
import com.sportshop.user.security.CurrentUser;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "cloudinary")
@RequestMapping("/api/reviews/media")
@RequiredArgsConstructor
public class ReviewMediaController {

    private final ReviewCloudinaryService reviewCloudinaryService;

    @PostMapping("/upload")
    public ResponseEntity<UploadedReviewMedia> upload(
            @AuthenticationPrincipal CurrentUser me,
            @RequestParam("file") MultipartFile file) {

        if (me == null) {
            return ResponseEntity.status(401).build();
        }

        return ResponseEntity.ok(
                reviewCloudinaryService.upload(file));
    }
}
