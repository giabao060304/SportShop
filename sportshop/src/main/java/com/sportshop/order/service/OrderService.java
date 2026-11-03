
package com.sportshop.order.service;

import com.sportshop.cart.entity.CartItem;
import com.sportshop.cart.service.CartService;
import com.sportshop.catalog.entity.Product;
import com.sportshop.catalog.entity.ProductVariant;
import com.sportshop.catalog.service.VariantLookupService;
import com.sportshop.common.dto.PageResponse;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.NotFoundException;
import com.sportshop.common.setting.SettingService;
import com.sportshop.inventory.service.StockService;
import com.sportshop.order.dto.OrderDtos.*;
import com.sportshop.order.entity.*;
import com.sportshop.order.repository.OrderItemRepository;
import com.sportshop.order.repository.OrderRepository;
import com.sportshop.order.repository.OrderStatusHistoryRepository;
import com.sportshop.promotion.dto.CouponResult;
import com.sportshop.promotion.service.CouponService;
import com.sportshop.user.dto.AddressDtos.AddressResponse;
import com.sportshop.user.service.AddressService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {

        private static final SecureRandom RANDOM = new SecureRandom();

        private final OrderItemRepository orderItemRepository;
        private final OrderRepository orderRepository;
        private final OrderStatusHistoryRepository historyRepository;
        private final CartService cartService;
        private final AddressService addressService;
        private final VariantLookupService variantLookup;
        private final StockService stockService;
        private final CouponService couponService;
        private final SettingService settings;

        // =========================================
        // TẠO ĐƠN HÀNG
        // =========================================

        @Transactional
        public OrderResponse placeOrder(
                        Long userId,
                        PlaceOrderRequest req) {

                if (req.paymentMethod() == null) {
                        throw new BusinessException(
                                        "Vui lòng chọn phương thức thanh toán");
                }

                List<CartItem> cartItems = new ArrayList<>(
                                cartService.getItems(userId));

                if (cartItems.isEmpty()) {
                        throw new BusinessException(
                                        "Giỏ hàng trống");
                }

                cartItems.sort(
                                Comparator.comparing(
                                                CartItem::getVariantId));

                AddressResponse addr = addressService.getOfUser(
                                userId,
                                req.addressId());

                Map<Long, ProductVariant> variants = variantLookup.findAllWithProduct(
                                cartItems.stream()
                                                .map(CartItem::getVariantId)
                                                .toList());

                List<OrderItem> orderItems = new ArrayList<>();

                BigDecimal subtotal = BigDecimal.ZERO;

                // =====================================
                // KIỂM TRA SẢN PHẨM VÀ TẠO ORDER ITEM
                // =====================================

                for (CartItem ci : cartItems) {

                        ProductVariant variant = variants.get(ci.getVariantId());

                        if (variant == null
                                        || !variant.isActive()
                                        || !variant.getProduct().isActive()) {
                                throw new BusinessException(
                                                "Giỏ hàng có sản phẩm đã ngừng bán");
                        }

                        if (ci.getQuantity() <= 0) {
                                throw new BusinessException(
                                                "Số lượng sản phẩm không hợp lệ");
                        }

                        Product product = variant.getProduct();

                        BigDecimal unitPrice = product.getPrice();

                        subtotal = subtotal.add(
                                        unitPrice.multiply(
                                                        BigDecimal.valueOf(
                                                                        ci.getQuantity())));

                        // NONE = Không in tên hoặc số áo
                        // Không để printingType là NULL

                        OrderItem item = OrderItem.builder()
                                        .variantId(variant.getId())
                                        .productName(product.getName())
                                        .size(variant.getSize())
                                        .color(variant.getColor())
                                        .unitPrice(unitPrice)
                                        .quantity(ci.getQuantity())
                                        .printingType("NONE")
                                        .printName(null)
                                        .printNumber(null)
                                        .printDescription(null)
                                        .build();

                        orderItems.add(item);
                }

                // =====================================
                // MÃ GIẢM GIÁ
                // =====================================

                CouponResult coupon = req.couponCode() == null
                                || req.couponCode().isBlank()
                                                ? null
                                                : couponService.validate(
                                                                req.couponCode(),
                                                                userId,
                                                                subtotal);

                BigDecimal discount = coupon == null
                                ? BigDecimal.ZERO
                                : coupon.discount();

                BigDecimal goods = subtotal.subtract(discount);

                if (goods.signum() < 0) {
                        goods = BigDecimal.ZERO;
                }

                // =====================================
                // PHÍ VẬN CHUYỂN
                // =====================================

                BigDecimal freeFrom = settings.getMoney(
                                "FREE_SHIP_THRESHOLD",
                                new BigDecimal("1000000"));

                BigDecimal shippingFee = goods.compareTo(freeFrom) >= 0
                                ? BigDecimal.ZERO
                                : settings.getMoney(
                                                "SHIPPING_FEE",
                                                new BigDecimal("30000"));

                BigDecimal totalAmount = goods.add(shippingFee);

                // =====================================
                // PHƯƠNG THỨC THANH TOÁN
                // =====================================

                PaymentMethod paymentMethod = req.paymentMethod();

                // Chỉ VNPay có thời hạn thanh toán
                // TPBank VietQR chờ đối soát thủ công
                boolean online = paymentMethod == PaymentMethod.VNPAY;

                int timeoutMinutes = settings.getInt(
                                "PAYMENT_TIMEOUT_MINUTES",
                                30);

                LocalDateTime expiresAt = online
                                ? LocalDateTime.now()
                                                .plusMinutes(timeoutMinutes)
                                : null;

                // =====================================
                // TẠO ORDER
                // =====================================

                Order order = Order.builder()
                                .orderCode(newOrderCode())
                                .userId(userId)
                                .receiverName(addr.receiverName())
                                .receiverPhone(addr.phone())
                                .shippingAddress(
                                                String.join(
                                                                ", ",
                                                                addr.street(),
                                                                addr.ward(),
                                                                addr.district(),
                                                                addr.province()))
                                .subtotal(subtotal)
                                .discountAmount(discount)
                                .shippingFee(shippingFee)
                                .totalAmount(totalAmount)
                                .couponId(
                                                coupon == null
                                                                ? null
                                                                : coupon.coupon().getId())
                                .status(OrderStatus.PENDING)
                                .paymentMethod(paymentMethod)
                                .paymentStatus(PaymentStatus.UNPAID)
                                .expiresAt(expiresAt)
                                .note(req.note())
                                .build();

                // Liên kết sản phẩm với đơn hàng
                for (OrderItem item : orderItems) {
                        order.addItem(item);
                }

                // Lưu đơn hàng và các sản phẩm
                orderRepository.saveAndFlush(order);

                // =====================================
                // TRỪ TỒN KHO
                // =====================================

                for (OrderItem item : order.getItems()) {

                        stockService.decrease(
                                        item.getVariantId(),
                                        item.getQuantity(),
                                        order.getId(),
                                        item.getProductName()
                                                        + " ("
                                                        + item.getSize()
                                                        + "/"
                                                        + item.getColor()
                                                        + ")");
                }

                // =====================================
                // GHI NHẬN MÃ GIẢM GIÁ
                // =====================================

                if (coupon != null) {
                        couponService.consume(
                                        coupon.coupon(),
                                        userId,
                                        order.getId(),
                                        discount);
                }

                // =====================================
                // XÓA GIỎ HÀNG
                // =====================================

                cartService.clear(userId);

                // =====================================
                // LƯU LỊCH SỬ TRẠNG THÁI
                // =====================================

                historyRepository.save(
                                OrderStatusHistory.builder()
                                                .orderId(order.getId())
                                                .toStatus(OrderStatus.PENDING)
                                                .changedBy(userId)
                                                .note("Khách đặt hàng")
                                                .build());

                return OrderResponse.from(order);
        }

        // =========================================
        // KIỂM TRA SẢN PHẨM ĐÃ MUA
        // =========================================

        @Transactional(readOnly = true)
        public com.sportshop.order.dto.PurchasedItem getPurchasedItem(
                        Long userId,
                        Long orderItemId) {

                OrderItem item = orderItemRepository
                                .findOwnedWithOrder(
                                                orderItemId,
                                                userId)
                                .orElseThrow(
                                                () -> new NotFoundException(
                                                                "Không tìm thấy sản phẩm trong đơn hàng"));

                if (item.getOrder().getStatus() != OrderStatus.COMPLETED) {
                        throw new BusinessException(
                                        "Chỉ được đánh giá sau khi đơn hoàn tất");
                }

                return new com.sportshop.order.dto.PurchasedItem(
                                item.getId(),
                                item.getVariantId());
        }

        // =========================================
        // DANH SÁCH ĐƠN HÀNG CỦA KHÁCH
        // =========================================

        @Transactional(readOnly = true)
        public PageResponse<OrderSummary> listMine(
                        Long userId,
                        OrderStatus status,
                        int page,
                        int size) {

                Pageable pageable = pageable(page, size);

                Page<Order> result = status == null
                                ? orderRepository.findByUserId(
                                                userId,
                                                pageable)
                                : orderRepository.findByUserIdAndStatus(
                                                userId,
                                                status,
                                                pageable);

                return PageResponse.from(
                                result.map(OrderSummary::from));
        }

        // =========================================
        // CHI TIẾT ĐƠN HÀNG CỦA KHÁCH
        // =========================================

        @Transactional(readOnly = true)
        public OrderResponse getMine(
                        Long userId,
                        Long orderId) {

                return OrderResponse.from(
                                getOwnedEntity(orderId, userId));
        }

        // =========================================
        // LẤY ORDER THUỘC NGƯỜI DÙNG
        // =========================================

        @Transactional(readOnly = true)
        public Order getOwnedEntity(
                        Long orderId,
                        Long userId) {

                return orderRepository
                                .findByIdAndUserId(
                                                orderId,
                                                userId)
                                .orElseThrow(
                                                () -> new NotFoundException(
                                                                "Không tìm thấy đơn hàng id = "
                                                                                + orderId));
        }

        // =========================================
        // ADMIN - DANH SÁCH ĐƠN HÀNG
        // =========================================

        @Transactional(readOnly = true)
        public PageResponse<OrderSummary> listAll(
                        OrderStatus status,
                        int page,
                        int size) {

                Pageable pageable = pageable(page, size);

                Page<Order> result = status == null
                                ? orderRepository.findAll(
                                                pageable)
                                : orderRepository.findByStatus(
                                                status,
                                                pageable);

                return PageResponse.from(
                                result.map(OrderSummary::from));
        }

        // =========================================
        // ADMIN - CHI TIẾT ĐƠN HÀNG
        // =========================================

        @Transactional(readOnly = true)
        public OrderResponse getById(
                        Long orderId) {

                return OrderResponse.from(
                                orderRepository.findById(orderId)
                                                .orElseThrow(
                                                                () -> new NotFoundException(
                                                                                "Không tìm thấy đơn hàng id = "
                                                                                                + orderId)));
        }

        // =========================================
        // PHÂN TRANG
        // =========================================

        private Pageable pageable(
                        int page,
                        int size) {

                return PageRequest.of(
                                Math.max(page, 0),
                                Math.min(
                                                Math.max(size, 1),
                                                50),
                                Sort.by("createdAt").descending());
        }

        // =========================================
        // TẠO MÃ ĐƠN HÀNG
        // =========================================

        private String newOrderCode() {

                return "DH"
                                + LocalDateTime.now().format(
                                                DateTimeFormatter.ofPattern(
                                                                "yyMMddHHmmss"))
                                + String.format(
                                                "%03d",
                                                RANDOM.nextInt(1000));
        }
}
