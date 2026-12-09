package com.finlogix.procurement.dto;

import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.procurement.entity.GoodsReceiptItemEntity;
import java.util.UUID;

/**
 * Response DTO representing a Goods Receipt line item with PostgreSQL generated
 * {@code usableQty}.
 */
public record GoodsReceiptItemResponse(
        UUID receiptItemId,
        UUID poItemId,
        int receivedQty,
        int damagedQty,
        int usableQty,
        GoodsReceiptIssueTag issueTag) {

    public static GoodsReceiptItemResponse from(GoodsReceiptItemEntity item) {
        int computedUsable = item.getUsableQty() != null
                ? item.getUsableQty()
                : item.getReceivedQty() - item.getDamagedQty();
        return new GoodsReceiptItemResponse(
                item.getReceiptItemId(),
                item.getPoItemId(),
                item.getReceivedQty(),
                item.getDamagedQty(),
                computedUsable,
                item.getIssueTag());
    }
}
