package com.orderflow.exception;

import org.springframework.http.HttpStatus;

public class DemoAdminForbiddenException extends ApiException {

    public DemoAdminForbiddenException() {
        super(HttpStatus.FORBIDDEN, "Demo administrator is not allowed to perform destructive operations.");
    }
}
