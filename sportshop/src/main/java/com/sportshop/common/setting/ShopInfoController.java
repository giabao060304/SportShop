package com.sportshop.common.setting;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequiredArgsConstructor
public class ShopInfoController {

    private final SettingService settings;

    public record ShopInfo(String name, String phone, BigDecimal shippingFee, BigDecimal freeShipThreshold) {
    }

    @GetMapping("/api/shop-info")
    public ShopInfo info() {
        return new ShopInfo(
                settings.getString("SHOP_NAME", "Sport Shop"),
                settings.getString("SHOP_PHONE", ""),
                settings.getMoney("SHIPPING_FEE", new BigDecimal("30000")),
                settings.getMoney("FREE_SHIP_THRESHOLD", new BigDecimal("1000000")));
    }
}