package com.finlogix.enums;

/**
 * Sales Order lifecycle states matching {@code sales_orders.status}.
 */
public enum SalesOrderStatus {
    PENDING_APPROVAL,
    AUTO_APPROVED,
    APPROVED,
    COMPLETED,
    REJECTED,
    CANCELLED
}
