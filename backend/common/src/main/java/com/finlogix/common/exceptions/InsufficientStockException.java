package com.finlogix.common.exceptions;

/**
 * Thrown when completing a sales order or adjusting stock would reduce
 * available_qty below zero.
 */
public class InsufficientStockException extends FinLogixException {

    public InsufficientStockException(String message) {
        super(message);
    }

    public InsufficientStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
