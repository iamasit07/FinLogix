package com.finlogix.enums;

/**
 * Primary guardrail reason triggering an approval request matching {@code approval_requests.trigger_reason}.
 */
public enum ApprovalTriggerReason {
    PO_LIMIT_EXCEEDED,
    PRICE_SPIKE,
    RISKY_VENDOR,
    DISCOUNT_CAP_EXCEEDED
}
