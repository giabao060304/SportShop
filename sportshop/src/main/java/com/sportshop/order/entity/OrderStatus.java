
package com.sportshop.order.entity;

public enum OrderStatus {

    PENDING, // Chờ xác nhận
    CONFIRMED, // Đã xác nhận
    PACKING, // Đang chuẩn bị hàng
    READY_TO_SHIP, // Chờ đơn vị vận chuyển lấy hàng
    SHIPPING, // Đơn vị vận chuyển đã nhận hàng
    COMPLETED, // Giao hàng thành công
    CANCELLED, // Đơn đã hủy
    DELIVERY_FAILED, // Giao hàng thất bại
    RETURNED; // Hàng đã hoàn trả

    /**
     * Kiểm tra chuyển trạng thái hợp lệ.
     * Không cho phép nhảy cóc.
     */
    public boolean canTransitionTo(OrderStatus next) {

        if (next == null || this == next) {
            return false;
        }

        return switch (this) {

            case PENDING ->
                next == CONFIRMED ||
                        next == CANCELLED;

            case CONFIRMED ->
                next == PACKING ||
                        next == CANCELLED;

            case PACKING ->
                next == READY_TO_SHIP;

            case READY_TO_SHIP ->
                next == SHIPPING;

            case SHIPPING ->
                next == COMPLETED ||
                        next == DELIVERY_FAILED;

            case COMPLETED ->
                next == RETURNED;

            case CANCELLED,
                    DELIVERY_FAILED,
                    RETURNED ->
                false;
        };
    }
}
