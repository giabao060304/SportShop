package com.sportshop.order.dto;

import com.sportshop.order.entity.ReturnRequest;
import com.sportshop.order.entity.ReturnStatus;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class ReturnDtos {

    private ReturnDtos() {
    }

    public record DecisionRequest(@Size(max = 500, message = "Ghi chú tối đa 500 ký tự") String note) {
    }

    public record ReturnRequestResponse(Long id, Long orderId, Long userId, String reason, ReturnStatus status,
            List<String> imageUrls, String staffNote, LocalDateTime createdAt, LocalDateTime decidedAt) {
        public static ReturnRequestResponse from(ReturnRequest r) {
            return new ReturnRequestResponse(r.getId(), r.getOrderId(), r.getUserId(), r.getReason(),
                    r.getStatus(), List.copyOf(r.getImageUrls()), r.getStaffNote(),
                    r.getCreatedAt(), r.getDecidedAt());
        }
    }
}