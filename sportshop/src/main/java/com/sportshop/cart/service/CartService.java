package com.sportshop.cart.service;

import com.sportshop.cart.dto.CartDtos.*;
import com.sportshop.cart.entity.Cart;
import com.sportshop.cart.entity.CartItem;
import com.sportshop.cart.repository.CartItemRepository;
import com.sportshop.cart.repository.CartRepository;
import com.sportshop.catalog.entity.Product;
import com.sportshop.catalog.entity.ProductVariant;
import com.sportshop.catalog.service.VariantLookupService;
import com.sportshop.common.exception.BusinessException;
import com.sportshop.common.exception.ConflictException;
import com.sportshop.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CartService {

    private static final int MAX_QTY_PER_LINE = 99;

    private final CartRepository cartRepository;
    private final CartItemRepository itemRepository;
    private final VariantLookupService variantLookup;

    @Transactional
    public CartResponse getCart(Long userId) {
        Cart cart = getOrCreate(userId);
        return toResponse(itemRepository.findByCartIdOrderByIdAsc(cart.getId()));
    }

    @Transactional
    public CartResponse addItem(Long userId, AddItemRequest req) {
        Cart cart = getOrCreate(userId);
        ProductVariant v = variantLookup.getWithProduct(req.variantId());
        ensureSellable(v);

        PrintingOptions printing = normalizePrinting(req);
        List<CartItem> variantItems = itemRepository.findByCartIdAndVariantIdOrderByIdAsc(cart.getId(), v.getId());
        CartItem item = variantItems.stream()
                .filter(i -> samePrinting(i, printing))
                .findFirst().orElse(null);
        int newQty = (item == null ? 0 : item.getQuantity()) + req.quantity(); // thêm trùng thì cộng dồn
        checkQuantity(v, newQty);
        checkAvailableQuantity(v, variantItems.stream().mapToInt(CartItem::getQuantity).sum() + req.quantity());

        if (item == null) {
            itemRepository.save(CartItem.builder()
                    .cartId(cart.getId()).variantId(v.getId()).quantity(newQty)
                    .printingType(printing.type()).printName(printing.name()).printNumber(printing.number())
                    .printDescription(printing.description()).build());
        } else {
            item.setQuantity(newQty);
        }
        return toResponse(itemRepository.findByCartIdOrderByIdAsc(cart.getId()));
    }

    @Transactional
    public CartResponse updateItem(Long userId, Long itemId, UpdateItemRequest req) {
        Cart cart = findCart(userId);
        CartItem item = findItem(cart, itemId);

        ProductVariant v = variantLookup.getWithProduct(item.getVariantId());
        ensureSellable(v);
        checkQuantity(v, req.quantity());
        int otherQuantity = itemRepository.findByCartIdAndVariantIdOrderByIdAsc(cart.getId(), v.getId()).stream()
                .filter(i -> !i.getId().equals(item.getId()))
                .mapToInt(CartItem::getQuantity).sum();
        checkAvailableQuantity(v, otherQuantity + req.quantity());

        item.setQuantity(req.quantity());
        return toResponse(itemRepository.findByCartIdOrderByIdAsc(cart.getId()));
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        Cart cart = findCart(userId);
        itemRepository.delete(findItem(cart, itemId));
        itemRepository.flush();
        return toResponse(itemRepository.findByCartIdOrderByIdAsc(cart.getId()));
    }

    // ===== Các hàm cho module order gọi =====

    @Transactional
    public List<CartItem> getItems(Long userId) {
        return cartRepository.findByUserIdForUpdate(userId)
                .map(c -> itemRepository.findByCartIdOrderByIdAsc(c.getId()))
                .orElse(List.of());
    }

    @Transactional
    public void clear(Long userId) {
        cartRepository.findByUserId(userId).ifPresent(c -> itemRepository.deleteByCartId(c.getId()));
    }

    // ===== nội bộ =====

    private Cart getOrCreate(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> cartRepository.save(Cart.builder().userId(userId).build()));
    }

    private Cart findCart(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Giỏ hàng trống"));
    }

    private CartItem findItem(Cart cart, Long itemId) {
        // tìm kèm cartId để không sửa/xóa được dòng của giỏ người khác
        return itemRepository.findByIdAndCartId(itemId, cart.getId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm trong giỏ"));
    }

    private void ensureSellable(ProductVariant v) {
        if (!v.isActive() || !v.getProduct().isActive()) {
            throw new BusinessException("Sản phẩm đã ngừng bán");
        }
    }

    /**
     * Kiểm tra tồn kho ở đây chỉ để báo sớm. Quyết định cuối cùng nằm ở
     * StockService.decrease() lúc đặt hàng.
     */
    private void checkQuantity(ProductVariant v, int qty) {
        if (qty > MAX_QTY_PER_LINE) {
            throw new BusinessException("Mỗi sản phẩm tối đa " + MAX_QTY_PER_LINE + " cái trong giỏ");
        }
        checkAvailableQuantity(v, qty);
    }

    private void checkAvailableQuantity(ProductVariant v, int qty) {
        if (v.getStockQuantity() < qty) {
            throw new ConflictException("Chỉ còn " + v.getStockQuantity() + " sản phẩm trong kho");
        }
    }

    private CartResponse toResponse(List<CartItem> items) {
        Map<Long, ProductVariant> variants = variantLookup.findAllWithProduct(
                items.stream().map(CartItem::getVariantId).toList());
        Map<Long, Integer> requestedByVariant = items.stream().collect(
                java.util.stream.Collectors.groupingBy(CartItem::getVariantId,
                        java.util.stream.Collectors.summingInt(CartItem::getQuantity)));

        List<CartItemResponse> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQty = 0;
        boolean hasUnavailable = false;

        for (CartItem i : items) {
            ProductVariant v = variants.get(i.getVariantId());
            Product p = v.getProduct();
            boolean available = v.isActive() && p.isActive()
                    && v.getStockQuantity() >= requestedByVariant.get(v.getId());
            BigDecimal unitPrice = v.getEffectivePrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(i.getQuantity()));

            lines.add(new CartItemResponse(i.getId(), v.getId(), p.getId(), p.getName(), v.getSize(),
                    v.getColor(), unitPrice, i.getQuantity(), lineTotal, v.getStockQuantity(), available,
                    i.getPrintingType() == null ? "NONE" : i.getPrintingType(), i.getPrintName(),
                    i.getPrintNumber(), i.getPrintDescription()));
            subtotal = subtotal.add(lineTotal);
            totalQty += i.getQuantity();
            hasUnavailable |= !available;
        }
        return new CartResponse(lines, totalQty, subtotal, hasUnavailable);
    }

    private PrintingOptions normalizePrinting(AddItemRequest req) {
        String type = req.printingType() == null || req.printingType().isBlank()
                ? "NONE"
                : req.printingType().trim().toUpperCase(Locale.ROOT);
        String name = trimToNull(req.printName());
        String number = trimToNull(req.printNumber());
        String description = trimToNull(req.printDescription());

        return switch (type) {
            case "NONE" -> new PrintingOptions(type, null, null, null);
            case "PLAYER" -> {
                if (name == null || number == null) {
                    throw new BusinessException("Hãy nhập tên và số áo cần in");
                }
                yield new PrintingOptions(type, name, number, null);
            }
            case "CUSTOM" -> {
                if (description == null) {
                    throw new BusinessException("Hãy mô tả nội dung cần in");
                }
                yield new PrintingOptions(type, null, null, description);
            }
            default -> throw new BusinessException("Kiểu in không hợp lệ");
        };
    }

    private boolean samePrinting(CartItem item, PrintingOptions options) {
        return options.type().equals(item.getPrintingType() == null ? "NONE" : item.getPrintingType())
                && equalNullable(options.name(), item.getPrintName())
                && equalNullable(options.number(), item.getPrintNumber())
                && equalNullable(options.description(), item.getPrintDescription());
    }

    private boolean equalNullable(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private record PrintingOptions(String type, String name, String number, String description) {
    }
}