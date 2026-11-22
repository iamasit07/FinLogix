package com.northstarcoders.finlogix.dao;

public class DataAccessException extends RuntimeException {
    private final String sqlState;
    public DataAccessException(String message, Throwable cause, String sqlState) {
        super(message, cause);
        this.sqlState = sqlState;
    }

    public String getSqlState() {
        return sqlState;
    }
}
