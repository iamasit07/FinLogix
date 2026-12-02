package com.finlogix.beans;

import com.finlogix.enums.GoodsReceiptIssueTag;

import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code goods_receipt_items}.
 * Note: {@code usableQty} is PostgreSQL {@code GENERATED ALWAYS AS (received_qty - damaged_qty) STORED}.
 */
public class GoodsReceiptItem {

    private UUID receiptItemId;
    private UUID receiptId;
    private UUID poItemId;
    private int receivedQty;
    private int damagedQty;
    private int usableQty;
    private GoodsReceiptIssueTag issueTag = GoodsReceiptIssueTag.NONE;

    public GoodsReceiptItem() {
    }

    public GoodsReceiptItem(UUID receiptItemId,
                            UUID receiptId,
                            UUID poItemId,
                            int receivedQty,
                            int damagedQty,
                            int usableQty,
                            GoodsReceiptIssueTag issueTag) {
        this.receiptItemId = receiptItemId;
        this.receiptId = receiptId;
        this.poItemId = poItemId;
        this.receivedQty = receivedQty;
        this.damagedQty = damagedQty;
        this.usableQty = usableQty;
        this.issueTag = issueTag;
    }

    public UUID getReceiptItemId() {
        return receiptItemId;
    }

    public void setReceiptItemId(UUID receiptItemId) {
        this.receiptItemId = receiptItemId;
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(UUID receiptId) {
        this.receiptId = receiptId;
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

    public int getUsableQty() {
        return usableQty;
    }

    public void setUsableQty(int usableQty) {
        this.usableQty = usableQty;
    }

    public GoodsReceiptIssueTag getIssueTag() {
        return issueTag;
    }

    public void setIssueTag(GoodsReceiptIssueTag issueTag) {
        this.issueTag = issueTag;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GoodsReceiptItem that)) {
            return false;
        }
        return Objects.equals(receiptItemId, that.receiptItemId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(receiptItemId);
    }
}
