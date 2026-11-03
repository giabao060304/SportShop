package com.sportshop.order.dto;

/** Một dòng hàng khách đã mua trong đơn đã hoàn tất. */
public record PurchasedItem(Long orderItemId, Long variantId) {
}