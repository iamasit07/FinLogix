package com.finlogix.dto;

import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.enums.GoodsReceiptIssueTag;

import java.util.UUID;

/**
 * Response DTO representing a Goods Receipt line item with computed {@code usableQty}.
 */
public class GoodsReceiptItemResponse {

    private final UUID receiptItemId;
    private final UUID poItemId;
    private final int receivedQty;
    private final int damagedQty;
    private final int usableQty;
    private final GoodsReceiptIssueTag issueTag;

    public GoodsReceiptItemResponse(UUID receiptItemId,
                                    UUID poItemId,
                                    int receivedQty,
                                    int damagedQty,
                                    int usableQty,
                                    GoodsReceiptIssueTag issueTag) {
        this.receiptItemId = receiptItemId;
        this.poItemId = poItemId;
        this.receivedQty = receivedQty;
        this.damagedQty = damagedQty;
        this.usableQty = usableQty;
        this.issueTag = issueTag;
    }

    public static GoodsReceiptItemResponse from(GoodsReceiptItem item) {
        return new GoodsReceiptItemResponse(
                item.getReceiptItemId(),
                item.getPoItemId(),
                item.getReceivedQty(),
                item.getDamagedQty(),
                item.getUsableQty(),
                item.getIssueTag()
        );
    }

    public UUID getReceiptItemId() {
        return receiptItemId;
    }

    public UUID getPoItemId() {
        return poItemId;
    }

    public int getReceivedQty() {
        return receivedQty;
    }

    public int getDamagedQty() {
        return damagedQty;
    }

    public int getUsableQty() {
        return usableQty;
    }

    public GoodsReceiptIssueTag getIssueTag() {
        return issueTag;
    }
}
