package com.sportshop.inventory.dto;

import com.sportshop.inventory.entity.StockMovement;
import com.sportshop.inventory.entity.StockReason;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public final class InventoryDtos {

        private InventoryDtos() {
        }

        public record ImportRequest(
                        @NotNull(message = "Thiếu variantId") Long variantId,
                        @Min(value = 1, message = "Số lượng nhập tối thiểu là 1") @Max(value = 100000, message = "Số lượng nhập quá lớn") int quantity,
                        @Size(max = 255) String note) {
        }

        public record AdjustRequest(
                        @NotNull(message = "Thiếu variantId") Long variantId,
                        int delta, // dương = tăng, âm = giảm; khác 0 (kiểm tra trong service)
                        @NotBlank(message = "Phải ghi lý do điều chỉnh") @Size(max = 255) String note) {
        }

        public record StockResult(Long variantId, int stockQuantity) {
        }

        public record MovementResponse(Long id, Long variantId, int changeQty, int stockAfter,
                        StockReason reason, Long refOrderId, String note,
                        Long createdBy, LocalDateTime createdAt) {
                public static MovementResponse from(StockMovement m) {
                        return new MovementResponse(m.getId(), m.getVariantId(), m.getChangeQty(), m.getStockAfter(),
                                        m.getReason(), m.getRefOrderId(), m.getNote(), m.getCreatedBy(),
                                        m.getCreatedAt());
                }
        }
}