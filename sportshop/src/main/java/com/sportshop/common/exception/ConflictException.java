package com.sportshop.common.exception;

import org.springframework.http.HttpStatus;

/** 409 - xung đột (vd: email đã tồn tại, hết hàng). */
public class ConflictException extends ApiException {
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}