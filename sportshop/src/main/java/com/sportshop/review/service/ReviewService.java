
package com.sportshop.review.service;

import com.sportshop.catalog.service.ProductService;
import com.sportshop.catalog.service.VariantLookupService;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.order.dto.PurchasedItem;
import com.sportshop.order.service.OrderQueryService;
import com.sportshop.review.dto.ReviewDtos.*;
import com.sportshop.review.entity.Review;
import com.sportshop.review.entity.ReviewMedia;
import com.sportshop.review.repository.ReviewMediaRepository;
import com.sportshop.review.repository.ReviewRepository;
import com.sportshop.user.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ReviewMediaRepository reviewMediaRepository;

    private final OrderQueryService orderQueries;
    private final VariantLookupService variantLookup;
    private final ProductService productService;
    private final UserService userService;

    /**
     * Tạo đánh giá sau khi khách đã mua hàng.
     */
    @Transactional
    public ReviewResponse create(
            Long userId,
            CreateReviewRequest req) {
        PurchasedItem item = orderQueries.getPurchasedItem(
                userId,
                req.orderItemId());

        if (reviewRepository.existsByOrderItemId(
                item.orderItemId())) {
            throw new ConflictException(
                    "Bạn đã đánh giá sản phẩm này rồi");
        }

        Long productId = variantLookup
                .getWithProduct(item.variantId())
                .getProduct()
                .getId();

        Review review = reviewRepository.save(
                Review.builder()
                        .productId(productId)
                        .userId(userId)
                        .orderItemId(item.orderItemId())
                        .rating(req.rating())
                        .comment(blankToNull(req.comment()))
                        .build());

        List<ReviewMedia> savedMedia = new ArrayList<>();

        if (req.media() != null && !req.media().isEmpty()) {

            if (req.media().size() > 5) {
                throw new IllegalArgumentException(
                        "Mỗi đánh giá chỉ được tối đa 5 ảnh/video");
            }

            for (int i = 0; i < req.media().size(); i++) {

                ReviewMediaRequest mediaReq = req.media().get(i);

                ReviewMedia media = ReviewMedia.builder()
                        .reviewId(review.getId())
                        .mediaUrl(mediaReq.url())
                        .mediaType(mediaReq.type())
                        .sortOrder(i)
                        .build();

                savedMedia.add(media);
            }

            savedMedia = reviewMediaRepository.saveAll(
                    savedMedia);
        }

        refreshStats(productId);

        Map<Long, String> names = userService.getFullNames(List.of(userId));

        return toResponse(review, names, savedMedia);
    }

    /**
     * Lấy danh sách đánh giá theo sản phẩm.
     */
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> list(
            Long productId,
            int page,
            int size) {
        var pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 50),
                Sort.by("createdAt")
                        .descending()
                        .and(Sort.by("id").descending()));

        Page<Review> result = reviewRepository.findByProductId(
                productId,
                pageable);

        List<Review> reviews = result.getContent();

        List<Long> reviewIds = reviews.stream()
                .map(Review::getId)
                .toList();

        List<ReviewMedia> allMedia = reviewIds.isEmpty()
                ? List.of()
                : reviewMediaRepository
                        .findByReviewIdInOrderBySortOrderAsc(
                                reviewIds);

        Map<Long, List<ReviewMedia>> mediaMap = allMedia.stream()
                .collect(
                        Collectors.groupingBy(
                                ReviewMedia::getReviewId));

        Map<Long, String> names = userService.getFullNames(
                reviews.stream()
                        .map(Review::getUserId)
                        .distinct()
                        .toList());

        return PageResponse.from(
                result.map(
                        r -> toResponse(
                                r,
                                names,
                                mediaMap.getOrDefault(
                                        r.getId(),
                                        List.of()))));
    }

    /**
     * Nhân viên xóa đánh giá vi phạm.
     */
    @Transactional
    public void delete(Long reviewId) {

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(
                        () -> new NotFoundException(
                                "Không tìm thấy đánh giá id = "
                                        + reviewId));

        reviewRepository.delete(review);
        reviewRepository.flush();

        refreshStats(review.getProductId());
    }

    /**
     * Cập nhật điểm đánh giá trung bình.
     */
    private void refreshStats(Long productId) {

        ReviewRepository.RatingStats stats = reviewRepository.stats(productId);

        BigDecimal avg = stats.getAverage() == null
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(
                        stats.getAverage()).setScale(
                                2,
                                RoundingMode.HALF_UP);

        productService.updateRating(
                productId,
                avg,
                stats.getTotal().intValue());
    }

    /**
     * Chuyển dữ liệu đánh giá sang response.
     */
    private ReviewResponse toResponse(
            Review review,
            Map<Long, String> names,
            List<ReviewMedia> media) {
        List<ReviewMediaResponse> mediaResponses = media.stream()
                .sorted(
                        Comparator.comparingInt(
                                ReviewMedia::getSortOrder))
                .map(
                        m -> new ReviewMediaResponse(
                                m.getId(),
                                m.getMediaUrl(),
                                m.getMediaType(),
                                m.getSortOrder()))
                .toList();

        return new ReviewResponse(
                review.getId(),
                review.getProductId(),
                names.getOrDefault(
                        review.getUserId(),
                        "Khách hàng"),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt(),
                mediaResponses);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }
}
