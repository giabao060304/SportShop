
package com.sportshop.payment.service;

import com.sportshop.common.exception.BusinessException;
import com.sportshop.order.dto.OrderDtos.OrderResponse;
import com.sportshop.order.entity.*;
import com.sportshop.order.repository.OrderRepository;
import com.sportshop.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BankTransferConfirmationService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    @Transactional
    public OrderResponse confirm(
            Long orderId,
            Long staffId,
            String bankTransactionCode) {

        if (bankTransactionCode == null
                || bankTransactionCode.isBlank()) {
            throw new BusinessException(
                    "Cần nhập mã giao dịch ngân hàng");
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy đơn hàng"));

        if (order.getPaymentMethod() != PaymentMethod.BANK_TRANSFER) {
            throw new BusinessException(
                    "Đơn hàng không sử dụng VietQR");
        }

        if (order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new BusinessException(
                    "Đơn hàng không ở trạng thái chưa thanh toán");
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessException(
                    "Đơn hàng đã hết hiệu lực hoặc đã được xử lý");
        }

        order.setPaymentStatus(PaymentStatus.PAID);

        historyRepository.save(
                OrderStatusHistory.builder()
                        .orderId(order.getId())
                        .fromStatus(order.getStatus())
                        .toStatus(order.getStatus())
                        .changedBy(staffId)
                        .note("Đã đối soát chuyển khoản TPBank. Mã GD: "
                                + bankTransactionCode)
                        .build());

        return OrderResponse.from(order);
    }
}
