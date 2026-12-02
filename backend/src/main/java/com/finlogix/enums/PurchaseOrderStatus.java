package com.finlogix.enums;

/**
 * Purchase Order lifecycle states matching {@code purchase_orders.status}.
 */
public enum PurchaseOrderStatus {
    PENDING_APPROVAL,
    APPROVED,
    RECEIVED,
    CANCELLED,
    REJECTED
}
