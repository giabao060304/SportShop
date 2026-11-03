package com.sportshop.common.exception;

import org.springframework.http.HttpStatus;

public class CatalogException extends RuntimeException {
    private final HttpStatus status;

    public CatalogException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static CatalogException notFound(String m) {
        return new CatalogException(HttpStatus.NOT_FOUND, m);
    }

    public static CatalogException conflict(String m) {
        return new CatalogException(HttpStatus.CONFLICT, m);
    }

    public static CatalogException badRequest(String m) {
        return new CatalogException(HttpStatus.BAD_REQUEST, m);
    }
}
