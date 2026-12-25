package com.sportshop.order.service;

import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.order.dto.OrderDtos.OrderResponse;
import com.sportshop.order.dto.OrderDtos.OrderSummary;
import com.sportshop.order.dto.PurchasedItem;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderItem;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.repository.OrderItemRepository;
import com.sportshop.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public PurchasedItem getPurchasedItem(Long userId, Long orderItemId) {
        OrderItem item = orderItemRepository.findOwnedWithOrder(orderItemId, userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm trong đơn hàng"));
        if (item.getOrder().getStatus() != OrderStatus.COMPLETED) {
            throw new BusinessException("Chỉ được đánh giá sau khi đơn hoàn tất");
        }
        return new PurchasedItem(item.getId(), item.getVariantId());
    }

    public PageResponse<OrderSummary> listMine(Long userId, OrderStatus status, int page, int size) {
        Pageable pageable = pageable(page, size);
        Page<Order> result = status == null
                ? orderRepository.findByUserId(userId, pageable)
                : orderRepository.findByUserIdAndStatus(userId, status, pageable);
        return PageResponse.from(result.map(OrderSummary::from));
    }

    public OrderResponse getMine(Long userId, Long orderId) {
        return OrderResponse.from(getOwnedEntity(orderId, userId));
    }

    public Order getOwnedEntity(Long orderId, Long userId) {
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id = " + orderId));
    }

    public PageResponse<OrderSummary> listAll(OrderStatus status, int page, int size) {
        Pageable pageable = pageable(page, size);
        Page<Order> result = status == null
                ? orderRepository.findAll(pageable)
                : orderRepository.findByStatus(status, pageable);
        return PageResponse.from(result.map(OrderSummary::from));
    }

    public OrderResponse getById(Long orderId) {
        return OrderResponse.from(orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id = " + orderId)));
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50), Sort.by("createdAt").descending());
    }
}
