package com.finlogix.procurement.dto;

import com.finlogix.common.enums.GoodsReceiptIssueTag;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Line item input when logging a Goods Receipt Note (GRN).
 */
public record ReceivePurchaseOrderItemRequest(
        @NotNull UUID poItemId,
        @Min(0) int receivedQty,
        @Min(0) int damagedQty,
        GoodsReceiptIssueTag issueTag) {
}
