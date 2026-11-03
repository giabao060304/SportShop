package com.sportshop.order.dto;

import com.sportshop.order.entity.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record PlaceOrderRequest(
            @NotNull(message = "Chọn địa chỉ giao hàng") Long addressId,
            @NotNull(message = "Chọn phương thức thanh toán") PaymentMethod paymentMethod,
            String couponCode,
            @Size(max = 255, message = "Ghi chú tối đa 255 ký tự") String note) {
    }

    public record ChangeStatusRequest(
            @NotNull(message = "Chọn trạng thái") OrderStatus status,
            @Size(max = 255) String note) {
    }

    public record OrderItemResponse(Long id, Long variantId, String productName, String size,
            String color, BigDecimal unitPrice, int quantity, BigDecimal lineTotal,
            String printingType, String printName, String printNumber, String printDescription) {
        public static OrderItemResponse from(OrderItem i) {
            return new OrderItemResponse(i.getId(), i.getVariantId(), i.getProductName(), i.getSize(),
                    i.getColor(), i.getUnitPrice(), i.getQuantity(),
                    i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())),
                    i.getPrintingType() == null ? "NONE" : i.getPrintingType(), i.getPrintName(),
                    i.getPrintNumber(), i.getPrintDescription());
        }
    }

    public record OrderResponse(Long id, String orderCode, OrderStatus status, PaymentMethod paymentMethod,
            PaymentStatus paymentStatus, String receiverName, String receiverPhone,
            String shippingAddress, BigDecimal subtotal, BigDecimal discountAmount,
            BigDecimal shippingFee, BigDecimal totalAmount, LocalDateTime expiresAt,
            String note, LocalDateTime createdAt, List<OrderItemResponse> items) {
        public static OrderResponse from(Order o) {
            return new OrderResponse(o.getId(), o.getOrderCode(), o.getStatus(), o.getPaymentMethod(),
                    o.getPaymentStatus(), o.getReceiverName(), o.getReceiverPhone(), o.getShippingAddress(),
                    o.getSubtotal(), o.getDiscountAmount(), o.getShippingFee(), o.getTotalAmount(),
                    o.getExpiresAt(), o.getNote(), o.getCreatedAt(),
                    o.getItems().stream().map(OrderItemResponse::from).toList());
        }
    }

    // Dùng cho danh sách: không kèm items để tránh truy vấn thừa
    public record OrderSummary(Long id, String orderCode, OrderStatus status, PaymentMethod paymentMethod,
            PaymentStatus paymentStatus, String receiverName, String receiverPhone,
            BigDecimal totalAmount, LocalDateTime createdAt) {
        public static OrderSummary from(Order o) {
            return new OrderSummary(o.getId(), o.getOrderCode(), o.getStatus(), o.getPaymentMethod(),
                    o.getPaymentStatus(), o.getReceiverName(), o.getReceiverPhone(),
                    o.getTotalAmount(), o.getCreatedAt());
        }
    }
}