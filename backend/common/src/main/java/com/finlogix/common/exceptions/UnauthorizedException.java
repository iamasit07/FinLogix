package com.finlogix.common.exceptions;

/**
 * Thrown when authentication credentials, bearer JWTs, or internal service
 * keys are missing, invalid, or expired (HTTP 401).
 */
public class UnauthorizedException extends FinLogixException {

    public UnauthorizedException(String message) {
        super(message);
    }

    public UnauthorizedException(String message, Throwable cause) {
        super(message, cause);
    }
}
