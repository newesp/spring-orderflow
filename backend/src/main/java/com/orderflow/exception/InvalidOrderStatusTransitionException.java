package com.orderflow.exception;

import org.springframework.http.HttpStatus;

public class InvalidOrderStatusTransitionException extends ApiException {

    public InvalidOrderStatusTransitionException(String fromStatus, String toStatus) {
        super(HttpStatus.UNPROCESSABLE_ENTITY,
                String.format("Invalid order status transition from '%s' to '%s'.", fromStatus, toStatus));
    }
}
