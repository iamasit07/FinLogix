package com.finlogix.common.exceptions;

/**
 * Thrown for unmapped persistence or PostgreSQL connectivity and query
 * execution failures.
 */
public class DataAccessException extends FinLogixException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
