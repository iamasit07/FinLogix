package com.finlogix.common.exceptions;

/**
 * Thrown when input validation fails (blank fields, invalid GSTIN/phone,
 * negative quantities, or FK violations).
 */
public class ValidationException extends FinLogixException {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
