package com.sportshop.order.service;

import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.entity.PaymentMethod;
import com.sportshop.order.entity.PaymentStatus;
import com.sportshop.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpirationJob {

    private final OrderRepository orderRepository;
    private final OrderStatusService orderStatusService;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.order.expire-check-ms:60000}")
    public void cancelExpiredOrders() {
        List<Long> ids = orderRepository.findExpiredIds(OrderStatus.PENDING, PaymentMethod.VNPAY,
                PaymentStatus.UNPAID, LocalDateTime.now(clock), PageRequest.of(0, 50));

        for (Long id : ids) {
            try {
                orderStatusService.cancelIfExpired(id); // đi qua proxy nên mỗi đơn 1 transaction riêng
                log.info("Đã tự hủy đơn id={} do quá hạn thanh toán", id);
            } catch (Exception e) {
                log.error("Không hủy được đơn id={}", id, e);
            }
        }
    }
}
