package com.sportshop.common.setting;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ShippingPolicy {

    private final SettingService settings;

    public BigDecimal standardFee() {
        return settings.getMoney("SHIPPING_FEE", BigDecimal.valueOf(30_000));
    }

    public BigDecimal freeShippingThreshold() {
        return settings.getMoney("FREE_SHIP_THRESHOLD", BigDecimal.valueOf(1_000_000));
    }

    public BigDecimal feeFor(BigDecimal discountedSubtotal) {
        return discountedSubtotal.compareTo(freeShippingThreshold()) >= 0 ? BigDecimal.ZERO : standardFee();
    }
}
