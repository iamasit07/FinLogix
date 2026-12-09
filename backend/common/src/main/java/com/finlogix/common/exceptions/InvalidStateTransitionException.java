package com.finlogix.common.exceptions;

/**
 * Thrown when an order or approval request cannot transition from its current
 * status.
 */
public class InvalidStateTransitionException extends FinLogixException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }

    public InvalidStateTransitionException(String message, Throwable cause) {
        super(message, cause);
    }
}
