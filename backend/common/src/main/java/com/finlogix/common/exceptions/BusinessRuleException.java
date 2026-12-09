package com.finlogix.common.exceptions;

/**
 * Thrown on domain invariant breaches or PostgreSQL CHECK constraint violations
 * (SQLState 23514).
 */
public class BusinessRuleException extends FinLogixException {

    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
