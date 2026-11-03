package com.sportshop.inventory.dto;

public record LowStockItem(Long variantId, String sku, String productName,
                String size, String color, int stockQuantity) {
}