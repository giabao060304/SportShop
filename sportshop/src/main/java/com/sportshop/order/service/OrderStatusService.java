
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

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStatusService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final StockService stockService;
    private final CouponService couponService;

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

        // Thanh toán online phải hoàn tất trước khi xác nhận.
        if (target == OrderStatus.CONFIRMED
                && (o.getPaymentMethod() == PaymentMethod.VNPAY
                        || o.getPaymentMethod() == PaymentMethod.BANK_TRANSFER)
                && o.getPaymentStatus() != PaymentStatus.PAID) {

            throw new BusinessException(
                    "Đơn thanh toán online chưa được thanh toán");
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

        /*
         * COD: ghi nhận khách đã thanh toán khi hãng vận chuyển
         * xác nhận giao thành công.
         *
         * Lưu ý: PAID ở đây biểu thị khách đã trả tiền COD,
         * không có nghĩa tiền đã được hãng vận chuyển
         * đối soát và chuyển về tài khoản cửa hàng.
         */
        if (target == OrderStatus.COMPLETED
                && o.getPaymentMethod() == PaymentMethod.COD) {

            o.setPaymentStatus(PaymentStatus.PAID);
        }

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

        o.setPaymentStatus(PaymentStatus.PAID);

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

        boolean refundable = o.getStatus() == OrderStatus.CANCELLED
                || o.getStatus() == OrderStatus.DELIVERY_FAILED
                || o.getStatus() == OrderStatus.RETURNED;

        if (!refundable
                || o.getPaymentStatus() != PaymentStatus.PAID) {

            throw new BusinessException(
                    "Chỉ hoàn tiền cho đơn đã hủy, "
                            + "giao thất bại hoặc đã trả hàng "
                            + "và đã thanh toán");
        }

        o.setPaymentStatus(PaymentStatus.REFUNDED);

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

        boolean expired = o.getStatus() == OrderStatus.PENDING
                && (o.getPaymentMethod() == PaymentMethod.VNPAY
                        || o.getPaymentMethod() == PaymentMethod.BANK_TRANSFER)
                && o.getPaymentStatus() == PaymentStatus.UNPAID
                && o.getExpiresAt() != null
                && o.getExpiresAt().isBefore(LocalDateTime.now());

        if (!expired) {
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

        for (OrderItem it : o.getItems()) {

            stockService.increase(
                    it.getVariantId(),
                    it.getQuantity(),
                    o.getId(),
                    StockReason.CANCEL);
        }

        couponService.release(o.getId());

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

        if (!from.canTransitionTo(target)) {

            throw new BusinessException(
                    "Không thể chuyển đơn từ "
                            + from
                            + " sang "
                            + target);
        }

        o.setStatus(target);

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

        for (OrderItem it : o.getItems()) {

            stockService.increase(
                    it.getVariantId(),
                    it.getQuantity(),
                    o.getId(),
                    StockReason.RETURN);
        }

        couponService.release(o.getId());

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
