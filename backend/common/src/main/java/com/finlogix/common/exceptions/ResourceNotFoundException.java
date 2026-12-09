package com.finlogix.common.exceptions;

/**
 * Thrown when a requested entity or singleton record cannot be found.
 */
public class ResourceNotFoundException extends FinLogixException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
