package com.finlogix.common.exceptions;

/**
 * Thrown when the creator/requester attempts to approve or reject their own
 * request (Maker != Checker invariant).
 */
public class SelfApprovalForbiddenException extends FinLogixException {

    public SelfApprovalForbiddenException(String message) {
        super(message);
    }

    public SelfApprovalForbiddenException(String message, Throwable cause) {
        super(message, cause);
    }
}
