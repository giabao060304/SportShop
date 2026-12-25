package com.sportshop.order.service;

import com.sportshop.cart.entity.CartItem;
import com.sportshop.cart.service.CartService;
import com.sportshop.catalog.entity.ProductVariant;
import com.sportshop.catalog.service.VariantLookupService;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.inventory.service.StockService;
import com.sportshop.order.dto.OrderDtos.OrderResponse;
import com.sportshop.order.dto.OrderDtos.PlaceOrderRequest;
import com.sportshop.order.entity.Order;
import com.sportshop.order.entity.OrderItem;
import com.sportshop.order.entity.OrderStatusHistory;
import com.sportshop.order.repository.OrderRepository;
import com.sportshop.order.repository.OrderStatusHistoryRepository;
import com.sportshop.promotion.dto.CouponResult;
import com.sportshop.promotion.service.CouponService;
import com.sportshop.user.dto.AddressDtos.AddressResponse;
import com.sportshop.user.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final CartService cartService;
    private final AddressService addressService;
    private final VariantLookupService variantLookup;
    private final StockService stockService;
    private final CouponService couponService;
    private final OrderFactory orderFactory;

    @Transactional
    public OrderResponse placeOrder(Long userId, PlaceOrderRequest req) {
        if (req.paymentMethod() == null) {
            throw new BusinessException("Vui lòng chọn phương thức thanh toán");
        }
        List<CartItem> cart = cartService.getItems(userId);
        if (cart.isEmpty()) {
            throw new BusinessException("Giỏ hàng trống");
        }

        AddressResponse address = addressService.getOfUser(userId, req.addressId());
        List<OrderItem> items = snapshotItems(cart);
        BigDecimal subtotal = items.stream().map(OrderItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        CouponResult coupon = req.couponCode() == null || req.couponCode().isBlank()
                ? null : couponService.validate(req.couponCode(), userId, subtotal);

        Order order = orderFactory.create(userId, req, address, subtotal, coupon);
        items.forEach(order::addItem);
        orderRepository.saveAndFlush(order);

        for (OrderItem item : order.getItems()) {
            stockService.decrease(item.getVariantId(), item.getQuantity(), order.getId(),
                    item.getProductName() + " (" + item.getSize() + "/" + item.getColor() + ")");
        }
        if (coupon != null) {
            couponService.consume(coupon.coupon(), userId, order.getId(), coupon.discount());
        }
        cartService.clear(userId);
        historyRepository.save(OrderStatusHistory.builder()
                .orderId(order.getId()).toStatus(order.getStatus()).changedBy(userId)
                .note("Khách đặt hàng").build());
        return OrderResponse.from(order);
    }

    private List<OrderItem> snapshotItems(List<CartItem> cart) {
        // Khóa tồn kho theo cùng thứ tự biến thể để tránh deadlock giữa các đơn.
        List<CartItem> sorted = cart.stream().sorted(Comparator.comparing(CartItem::getVariantId)).toList();
        Map<Long, ProductVariant> variants = variantLookup.findAllWithProduct(
                sorted.stream().map(CartItem::getVariantId).toList());
        return sorted.stream()
                .map(item -> OrderItem.snapshot(variants.get(item.getVariantId()), item.getQuantity()))
                .toList();
    }
}
