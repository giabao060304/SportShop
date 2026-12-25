
package com.sportshop.order.entity;

public enum PaymentMethod {
    COD,
    VNPAY,
    BANK_TRANSFER;

    public boolean requiresPrepayment() {
        return this == VNPAY || this == BANK_TRANSFER;
    }
}
