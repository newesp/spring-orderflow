package com.orderflow.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenAdminException extends ApiException {

    public ForbiddenAdminException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
