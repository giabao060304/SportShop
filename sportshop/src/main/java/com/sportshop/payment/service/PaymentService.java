
package com.sportshop.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.sportshop.common.exception.BusinessException;

import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.entity.PaymentStatus;

import com.sportshop.order.service.OrderService;
import com.sportshop.order.service.OrderStatusService;

import com.sportshop.payment.dto.PaymentDtos.*;
import com.sportshop.payment.entity.Payment;
import com.sportshop.payment.entity.TransactionStatus;
import com.sportshop.payment.gateway.VnPayGateway;
import com.sportshop.payment.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

        private final PaymentRepository paymentRepository;
        private final OrderService orderService;
        private final OrderStatusService orderStatusService;
        private final VnPayGateway gateway;
        private final ObjectMapper objectMapper;

        // ==========================================
        // THÔNG TIN NGÂN HÀNG TPBANK
        // ==========================================

        @Value("${app.payment.bank.bin:970423}")
        private String bankBin;

        @Value("${app.payment.bank.account:75822333333}")
        private String bankAccount;

        @Value("${app.payment.bank.name:DONG GIA BAO}")
        private String bankName;

        // ==========================================
        // KẾT QUẢ XỬ LÝ THANH TOÁN
        // ==========================================

        public record ProcessResult(
                        String rspCode,
                        String message,
                        Payment payment) {
        }

        // ==========================================
        // THANH TOÁN TPBANK - VIETQR
        // ==========================================

        @Transactional(readOnly = true)
        public Map<String, Object> getVietQr(
                        Long userId,
                        Long orderId) {

                // Chỉ lấy đơn hàng thuộc người dùng
                Order order = orderService.getOwnedEntity(
                                orderId,
                                userId);

                // Kiểm tra phương thức thanh toán
                if (order.getPaymentMethod() != PaymentMethod.BANK_TRANSFER) {
                        throw new BusinessException(
                                        "Đơn hàng không sử dụng chuyển khoản ngân hàng");
                }

                // Lấy số tiền chính thức từ đơn hàng
                BigDecimal amount = order.getTotalAmount();

                if (amount == null ||
                                amount.signum() <= 0) {
                        throw new BusinessException(
                                        "Số tiền thanh toán không hợp lệ");
                }

                // Nội dung chuyển khoản duy nhất theo ID đơn
                String transferContent = "SPORTSHOP" + order.getId();

                // Tạo URL ảnh VietQR TPBank
                String qrUrl = "https://img.vietqr.io/image/"
                                + bankBin
                                + "-"
                                + bankAccount
                                + "-compact2.png"
                                + "?amount="
                                + amount.toBigIntegerExact()
                                + "&addInfo="
                                + URLEncoder.encode(
                                                transferContent,
                                                StandardCharsets.UTF_8)
                                + "&accountName="
                                + URLEncoder.encode(
                                                bankName,
                                                StandardCharsets.UTF_8);

                // Trả dữ liệu cho frontend
                return Map.of(
                                "orderId", order.getId(),
                                "amount", amount,
                                "bankBin", bankBin,
                                "bankAccount", bankAccount,
                                "bankName", bankName,
                                "transferContent", transferContent,
                                "qrUrl", qrUrl,
                                "paymentStatus",
                                order.getPaymentStatus().name());
        }

        // ==========================================
        // VNPAY - GIỮ TƯƠNG THÍCH ĐƠN HÀNG CŨ
        // ==========================================

        @Transactional
        public PaymentUrlResponse createVnPayUrl(
                        Long userId,
                        Long orderId,
                        String ip) {

                Order order = orderService.getOwnedEntity(
                                orderId,
                                userId);

                if (order.getPaymentMethod() != PaymentMethod.VNPAY) {
                        throw new BusinessException(
                                        "Đơn hàng không thanh toán bằng VNPay");
                }

                if (order.getPaymentStatus() == PaymentStatus.PAID) {
                        throw new BusinessException(
                                        "Đơn hàng đã được thanh toán");
                }

                if (order.getStatus() != OrderStatus.PENDING
                                || order.getExpiresAt() == null
                                || order.getExpiresAt().isBefore(
                                                LocalDateTime.now())) {
                        throw new BusinessException(
                                        "Đơn hàng đã hết hạn thanh toán hoặc đã hủy");
                }

                Payment payment = paymentRepository.save(
                                Payment.builder()
                                                .orderId(order.getId())
                                                .method(PaymentMethod.VNPAY)
                                                .amount(order.getTotalAmount())
                                                .status(TransactionStatus.PENDING)
                                                .build());

                String url = gateway.buildPaymentUrl(
                                payment.getId(),
                                payment.getAmount(),
                                order.getOrderCode(),
                                ip,
                                order.getExpiresAt());

                return new PaymentUrlResponse(
                                url,
                                order.getExpiresAt());
        }

        // ==========================================
        // XỬ LÝ CALLBACK VNPAY
        // ==========================================

        @Transactional
        public ProcessResult process(
                        Map<String, String> params) {

                // Kiểm tra chữ ký VNPay
                if (!gateway.verify(params)) {
                        return new ProcessResult(
                                        "97",
                                        "Invalid signature",
                                        null);
                }

                Long paymentId;
                long paidAmount;

                try {
                        paymentId = Long.parseLong(
                                        params.get("vnp_TxnRef"));

                        paidAmount = Long.parseLong(
                                        params.get("vnp_Amount"));

                } catch (
                                NumberFormatException
                                | NullPointerException ex) {
                        return new ProcessResult(
                                        "99",
                                        "Invalid data",
                                        null);
                }

                // Khóa bản ghi để tránh xử lý trùng
                Payment payment = paymentRepository
                                .findByIdForUpdate(paymentId)
                                .orElse(null);

                if (payment == null) {
                        return new ProcessResult(
                                        "01",
                                        "Order not found",
                                        null);
                }

                // Kiểm tra số tiền thanh toán
                long expectedAmount;

                try {
                        expectedAmount = payment
                                        .getAmount()
                                        .longValueExact() * 100;
                } catch (ArithmeticException ex) {
                        return new ProcessResult(
                                        "04",
                                        "Invalid amount",
                                        payment);
                }

                if (paidAmount != expectedAmount) {
                        return new ProcessResult(
                                        "04",
                                        "Invalid amount",
                                        payment);
                }

                // Ngăn xác nhận thanh toán nhiều lần
                if (payment.getStatus() != TransactionStatus.PENDING) {
                        return new ProcessResult(
                                        "02",
                                        "Order already confirmed",
                                        payment);
                }

                payment.setGatewayResponse(
                                toJson(params));

                boolean success = "00".equals(
                                params.get("vnp_ResponseCode"))
                                && "00".equals(
                                                params.get("vnp_TransactionStatus"));

                if (success) {

                        payment.setStatus(
                                        TransactionStatus.SUCCESS);

                        payment.setTransactionCode(
                                        params.get("vnp_TransactionNo"));

                        payment.setPaidAt(
                                        LocalDateTime.now());

                        orderStatusService.markPaid(
                                        payment.getOrderId());

                } else {

                        payment.setStatus(
                                        TransactionStatus.FAILED);
                }

                return new ProcessResult(
                                "00",
                                "Confirm Success",
                                payment);
        }

        // ==========================================
        // XỬ LÝ KẾT QUẢ TRẢ VỀ TỪ VNPAY
        // ==========================================

        @Transactional
        public PaymentResultResponse handleReturn(
                        Map<String, String> params) {

                ProcessResult result = process(params);

                if (result.payment() == null) {
                        return new PaymentResultResponse(
                                        false,
                                        null,
                                        "Dữ liệu thanh toán không hợp lệ");
                }

                Payment payment = result.payment();

                return switch (payment.getStatus()) {

                        case SUCCESS ->
                                new PaymentResultResponse(
                                                true,
                                                payment.getOrderId(),
                                                "Thanh toán thành công");

                        case FAILED ->
                                new PaymentResultResponse(
                                                false,
                                                payment.getOrderId(),
                                                "Thanh toán không thành công");

                        default ->
                                new PaymentResultResponse(
                                                false,
                                                payment.getOrderId(),
                                                "Giao dịch đang xử lý");
                };
        }

        // ==========================================
        // CHUYỂN DỮ LIỆU CALLBACK THÀNH JSON
        // ==========================================

        private String toJson(
                        Map<String, String> params) {

                try {
                        return objectMapper.writeValueAsString(
                                        params);

                } catch (JsonProcessingException ex) {
                        log.warn(
                                        "Không thể chuyển dữ liệu thanh toán thành JSON",
                                        ex);

                        return params.toString();
                }
        }
}
