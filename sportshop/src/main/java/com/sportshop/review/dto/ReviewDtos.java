
package com.sportshop.review.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

public final class ReviewDtos {

        private ReviewDtos() {
        }

        public record ReviewMediaRequest(
                        @NotBlank(message = "Thiếu đường dẫn tệp") @Size(max = 1000) String url,

                        @NotBlank(message = "Thiếu loại tệp") @Pattern(regexp = "IMAGE|VIDEO", message = "Loại tệp phải là IMAGE hoặc VIDEO") String type) {
        }

        public record CreateReviewRequest(
                        @NotNull(message = "Thiếu orderItemId") Long orderItemId,

                        @Min(value = 1, message = "Điểm từ 1 đến 5") @Max(value = 5, message = "Điểm từ 1 đến 5") int rating,

                        @Size(max = 1000, message = "Bình luận tối đa 1000 ký tự") String comment,

                        @Valid @Size(max = 5, message = "Mỗi đánh giá chỉ được tối đa 5 ảnh/video") List<ReviewMediaRequest> media) {
        }

        public record ReviewMediaResponse(
                        Long id,
                        String url,
                        String type,
                        int sortOrder) {
        }

        public record ReviewResponse(
                        Long id,
                        Long productId,
                        String userName,
                        int rating,
                        String comment,
                        LocalDateTime createdAt,
                        List<ReviewMediaResponse> media) {
        }
}
