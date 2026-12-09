package com.finlogix.common.exceptions;

/**
 * Thrown when a unique constraint is violated (e.g., duplicate SKU, email,
 * GSTIN, or display code).
 */
public class DuplicateResourceException extends FinLogixException {

    public DuplicateResourceException(String message) {
        super(message);
    }

    public DuplicateResourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
