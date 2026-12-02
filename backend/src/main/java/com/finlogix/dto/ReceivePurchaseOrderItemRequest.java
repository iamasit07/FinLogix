package com.finlogix.dto;

import com.finlogix.enums.GoodsReceiptIssueTag;

import java.util.UUID;

/**
 * Line item input when logging a Goods Receipt (GRN).
 */
public class ReceivePurchaseOrderItemRequest {

    private UUID poItemId;
    private int receivedQty;
    private int damagedQty;
    private GoodsReceiptIssueTag issueTag;

    public ReceivePurchaseOrderItemRequest() {
    }

    public ReceivePurchaseOrderItemRequest(UUID poItemId,
                                           int receivedQty,
                                           int damagedQty,
                                           GoodsReceiptIssueTag issueTag) {
        this.poItemId = poItemId;
        this.receivedQty = receivedQty;
        this.damagedQty = damagedQty;
        this.issueTag = issueTag;
    }

    public UUID getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(UUID poItemId) {
        this.poItemId = poItemId;
    }

    public int getReceivedQty() {
        return receivedQty;
    }

    public void setReceivedQty(int receivedQty) {
        this.receivedQty = receivedQty;
    }

    public int getDamagedQty() {
        return damagedQty;
    }

    public void setDamagedQty(int damagedQty) {
        this.damagedQty = damagedQty;
    }

    public GoodsReceiptIssueTag getIssueTag() {
        return issueTag;
    }

    public void setIssueTag(GoodsReceiptIssueTag issueTag) {
        this.issueTag = issueTag;
    }
}
