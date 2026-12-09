package com.finlogix.common.exceptions;

/**
 * Thrown when a B2B sales order pushes customer open exposure above
 * credit_limit.
 */
public class CreditLimitExceededException extends FinLogixException {

    public CreditLimitExceededException(String message) {
        super(message);
    }

    public CreditLimitExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}
