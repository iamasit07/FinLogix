package com.finlogix.common.exceptions;

/**
 * Base unchecked domain exception for the FinLogix platform.
 */
public class FinLogixException extends RuntimeException {

    public FinLogixException(String message) {
        super(message);
    }

    public FinLogixException(String message, Throwable cause) {
        super(message, cause);
    }
}
