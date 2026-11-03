package com.sportshop.common.exception;

import org.springframework.http.HttpStatus;

/** 400 - vi phạm quy tắc nghiệp vụ (vd: mã giảm giá hết hạn). */
public class BusinessException extends ApiException {
    public BusinessException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}