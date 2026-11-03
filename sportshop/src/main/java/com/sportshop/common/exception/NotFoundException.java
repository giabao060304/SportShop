package com.sportshop.common.exception;

import org.springframework.http.HttpStatus;

/** 404 - không tìm thấy dữ liệu. */
public class NotFoundException extends ApiException {
    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}