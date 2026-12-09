package com.finlogix.common.exceptions;

/**
 * Thrown when an authenticated actor lacks the required RBAC role for an
 * operation (HTTP 403).
 */
public class ForbiddenException extends FinLogixException {

    public ForbiddenException(String message) {
        super(message);
    }

    public ForbiddenException(String message, Throwable cause) {
        super(message, cause);
    }
}
