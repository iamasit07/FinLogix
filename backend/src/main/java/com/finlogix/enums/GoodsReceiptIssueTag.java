package com.finlogix.enums;

/**
 * Goods receipt line item defect/issue classifications matching {@code goods_receipt_items.issue_tag}.
 */
public enum GoodsReceiptIssueTag {
    NONE,
    BROKEN_IN_TRANSIT,
    DEFECTIVE,
    SHORT_SUPPLY,
    WRONG_SPEC
}
