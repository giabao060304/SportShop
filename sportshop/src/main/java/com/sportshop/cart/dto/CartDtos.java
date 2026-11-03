package com.sportshop.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record AddItemRequest(
            @NotNull(message = "Thiếu variantId") Long variantId,
            @Min(value = 1, message = "Số lượng tối thiểu là 1") @Max(value = 99, message = "Số lượng tối đa là 99") int quantity,
            @Pattern(regexp = "NONE|PLAYER|CUSTOM", message = "Kiểu in không hợp lệ") String printingType,
            @Size(max = 30, message = "Tên in tối đa 30 ký tự") String printName,
            @Pattern(regexp = "^$|^[0-9]{1,2}$", message = "Số áo chỉ gồm 1 hoặc 2 chữ số") String printNumber,
            @Size(max = 255, message = "Mô tả in tối đa 255 ký tự") String printDescription) {
    }

    public record UpdateItemRequest(
            @Min(value = 1, message = "Số lượng tối thiểu là 1") @Max(value = 99, message = "Số lượng tối đa là 99") int quantity) {
    }

    public record CartItemResponse(Long itemId, Long variantId, Long productId, String productName,
            String size, String color, BigDecimal unitPrice, int quantity,
            BigDecimal lineTotal, int stockQuantity, boolean available, String printingType,
            String printName, String printNumber, String printDescription) {
    }

    public record CartResponse(List<CartItemResponse> items, int totalQuantity,
            BigDecimal subtotal, boolean hasUnavailableItems) {
    }
}