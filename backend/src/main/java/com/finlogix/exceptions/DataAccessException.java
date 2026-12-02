package com.finlogix.exceptions;

/**
 * Thrown for unmapped JDBC or PostgreSQL connectivity and query execution
 * failures.
 */
public class DataAccessException extends FinLogixException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
