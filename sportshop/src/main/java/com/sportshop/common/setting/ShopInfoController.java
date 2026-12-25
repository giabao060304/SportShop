package com.sportshop.common.setting;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequiredArgsConstructor
public class ShopInfoController {

    private final SettingService settings;
    private final ShippingPolicy shipping;

    public record ShopInfo(String name, String phone, BigDecimal shippingFee, BigDecimal freeShipThreshold) {
    }

    @GetMapping("/api/shop-info")
    public ShopInfo info() {
        return new ShopInfo(
                settings.getString("SHOP_NAME", "Sport Shop"),
                settings.getString("SHOP_PHONE", ""),
                shipping.standardFee(),
                shipping.freeShippingThreshold());
    }
}
