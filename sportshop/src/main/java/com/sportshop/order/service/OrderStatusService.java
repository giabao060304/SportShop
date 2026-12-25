package com.sportshop.order.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.inventory.entity.StockReason;
import com.sportshop.inventory.service.StockService;
import com.sportshop.order.dto.OrderDtos.OrderResponse;
import com.sportshop.order.entity.*;
import com.sportshop.order.repository.OrderRepository;
import com.sportshop.order.repository.OrderStatusHistoryRepository;
import com.sportshop.promotion.service.CouponService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStatusService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final StockService stockService;
    private final CouponService couponService;
    private final Clock clock;

    /**
     * STAFF / ADMIN thay đổi trạng thái đơn hàng.
     *
     * Với đơn vị vận chuyển bên ngoài:
     * - SHIPPING: ghi nhận hãng vận chuyển đã lấy hàng.
     * - COMPLETED: ghi nhận hãng vận chuyển báo giao thành công.
     *
     * Các thao tác cần có căn cứ xác nhận thực tế.
     */
    @Transactional
    public OrderResponse changeStatus(
            Long orderId,
            OrderStatus target,
            Long staffId,
            String note) {

        Order o = lock(orderId);

        if (target == null) {
            throw new BusinessException(
                    "Vui lòng chọn trạng thái đơn hàng");
        }

        if (target == OrderStatus.CANCELLED) {
            cancelInternal(
                    o,
                    staffId,
                    hasText(note)
                            ? note
                            : "Nhân viên hủy đơn");
            return OrderResponse.from(o);
        }

        if (target == OrderStatus.RETURNED) {
            throw new BusinessException(
                    "Trả hàng phải được xử lý qua yêu cầu trả hàng của khách");
        }

        if (target == OrderStatus.DELIVERY_FAILED) {
            markDeliveryFailed(o, staffId, note);
            return OrderResponse.from(o);
        }

        String statusNote = note;

        switch (target) {

            case CONFIRMED -> {
                if (!hasText(statusNote)) {
                    statusNote = "Nhân viên xác nhận đơn hàng";
                }
            }

            case PACKING -> {
                if (!hasText(statusNote)) {
                    statusNote = "Bắt đầu chuẩn bị và đóng gói hàng";
                }
            }

            case READY_TO_SHIP -> {
                if (!hasText(statusNote)) {
                    statusNote = "Đã đóng gói, chờ đơn vị vận chuyển lấy hàng";
                }
            }

            case SHIPPING -> {
                requireEvidence(
                        statusNote,
                        "Vui lòng nhập mã vận đơn hoặc thông tin "
                                + "xác nhận đơn vị vận chuyển đã lấy hàng");
            }

            case COMPLETED -> {
                requireEvidence(
                        statusNote,
                        "Vui lòng nhập thông tin xác nhận "
                                + "giao hàng thành công từ đơn vị vận chuyển");
            }

            default -> {
                // Các trạng thái còn lại được xử lý riêng
                // hoặc kiểm tra bằng canTransitionTo().
            }
        }

        transition(
                o,
                target,
                staffId,
                statusNote);

        return OrderResponse.from(o);
    }

    /**
     * Khách tự hủy đơn.
     * Chỉ được hủy đơn thuộc tài khoản của mình
     * và khi trạng thái cho phép.
     */
    @Transactional
    public void cancelByCustomer(
            Long orderId,
            Long userId) {

        Order o = lock(orderId);

        if (!o.getUserId().equals(userId)) {
            throw new NotFoundException(
                    "Không tìm thấy đơn hàng id = " + orderId);
        }

        cancelInternal(
                o,
                userId,
                "Khách hủy đơn");
    }

    /**
     * Module thanh toán gọi khi nhận được
     * thông báo thanh toán thành công.
     *
     * Có thể gọi nhiều lần.
     */
    @Transactional
    public void markPaid(Long orderId) {

        Order o = lock(orderId);

        if (o.getPaymentStatus() == PaymentStatus.PAID) {
            return;
        }

        o.markPaid();

        String note = "Thanh toán VNPay thành công";

        if (o.getStatus() == OrderStatus.CANCELLED) {

            note += " - ĐƠN ĐÃ HỦY, CẦN HOÀN TIỀN";

            log.warn(
                    "Đơn {} đã hủy nhưng nhận được tiền VNPay, "
                            + "cần hoàn tiền thủ công",
                    o.getOrderCode());
        }

        historyRepository.save(
                OrderStatusHistory.builder()
                        .orderId(o.getId())
                        .fromStatus(o.getStatus())
                        .toStatus(o.getStatus())
                        .note(note)
                        .build());
    }

    /**
     * Nhân viên xác nhận đã hoàn tiền.
     */
    @Transactional
    public OrderResponse markRefunded(
            Long orderId,
            Long staffId) {

        Order o = lock(orderId);

        o.markRefunded();

        historyRepository.save(
                OrderStatusHistory.builder()
                        .orderId(o.getId())
                        .fromStatus(o.getStatus())
                        .toStatus(o.getStatus())
                        .changedBy(staffId)
                        .note("Đã hoàn tiền cho khách")
                        .build());

        return OrderResponse.from(o);
    }

    /**
     * Job tự hủy đơn quá hạn thanh toán.
     */
    @Transactional
    public void cancelIfExpired(Long orderId) {

        Order o = lock(orderId);

        if (!o.isPaymentExpired(LocalDateTime.now(clock))) {
            return;
        }

        cancelInternal(
                o,
                null,
                "Quá hạn thanh toán, hệ thống tự hủy");
    }

    // ==========================================
    // INTERNAL METHODS
    // ==========================================

    /**
     * Hủy đơn và hoàn tồn kho.
     */
    private void cancelInternal(
            Order o,
            Long actorId,
            String note) {

        if (!o.getStatus().canTransitionTo(
                OrderStatus.CANCELLED)) {

            throw new BusinessException(
                    "Không thể hủy đơn đang ở trạng thái "
                            + o.getStatus());
        }

        restoreStockAndCoupon(o, StockReason.CANCEL);

        if (o.getPaymentStatus() == PaymentStatus.PAID) {
            note += " (đã thanh toán, cần hoàn tiền cho khách)";
        }

        transition(
                o,
                OrderStatus.CANCELLED,
                actorId,
                note);
    }

    /**
     * Chuyển trạng thái và lưu lịch sử.
     */
    private void transition(
            Order o,
            OrderStatus target,
            Long actorId,
            String note) {

        OrderStatus from = o.getStatus();

        o.transitionTo(target);

        historyRepository.save(
                OrderStatusHistory.builder()
                        .orderId(o.getId())
                        .fromStatus(from)
                        .toStatus(target)
                        .changedBy(actorId)
                        .note(note)
                        .build());
    }

    /**
     * Giao thất bại và hàng đã thực tế hoàn về kho.
     *
     * Không gọi phương thức này chỉ vì shipper
     * báo giao không thành công trong một lần giao.
     */
    private void markDeliveryFailed(
            Order o,
            Long staffId,
            String note) {

        if (!o.getStatus().canTransitionTo(
                OrderStatus.DELIVERY_FAILED)) {

            throw new BusinessException(
                    "Chỉ đơn đang vận chuyển mới có thể "
                    + "xử lý giao hàng thất bại");
        }

        requireEvidence(
                note,
                "Phải xác nhận hàng đã hoàn về kho "
                + "và nhập thông tin kiểm nhận trước khi "
                + "đánh dấu giao hàng thất bại");

        restoreStockAndCoupon(o, StockReason.RETURN);

        String finalNote = note.trim();

        if (o.getPaymentStatus() == PaymentStatus.PAID) {
            finalNote += " (đã thanh toán, cần hoàn tiền)";
        }

        transition(
                o,
                OrderStatus.DELIVERY_FAILED,
                staffId,
                finalNote);
    }

    private void restoreStockAndCoupon(Order order, StockReason reason) {
        for (OrderItem item : order.getItems()) {
            stockService.increase(item.getVariantId(), item.getQuantity(), order.getId(), reason);
        }
        couponService.release(order.getId());
    }

    /**
     * Kiểm tra thông tin xác nhận.
     */
    private void requireEvidence(
            String note,
            String message) {

        if (!hasText(note)) {
            throw new BusinessException(message);
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * Khóa đơn hàng khi cập nhật.
     */
    private Order lock(Long orderId) {

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(
                        () -> new NotFoundException(
                                "Không tìm thấy đơn hàng id = "
                                + orderId)
                );
    }
}
