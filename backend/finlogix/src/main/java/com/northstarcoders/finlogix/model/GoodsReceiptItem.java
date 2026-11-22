package com.northstarcoders.finlogix.model;

import com.northstarcoders.finlogix.model.enums.IssueTag;

public class GoodsReceiptItem {
    private long receiptItemId;
    private long receiptId;
    private long poItemId;
    private int receivedQuantity;
    private int damagedQuantity;
    private int usableQuantity;
    private IssueTag issueTag = IssueTag.NONE;

    public long getReceiptItemId() {
        return receiptItemId;
    }

    public void setReceiptItemId(long receiptItemId) {
        this.receiptItemId = receiptItemId;
    }

    public long getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(long receiptId) {
        this.receiptId = receiptId;
    }

    public long getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(long poItemId) {
        this.poItemId = poItemId;
    }

    public int getReceivedQuantity() {
        return receivedQuantity;
    }

    public void setReceivedQuantity(int receivedQuantity) {
        this.receivedQuantity = receivedQuantity;
    }

    public int getDamagedQuantity() {
        return damagedQuantity;
    }

    public void setDamagedQuantity(int damagedQuantity) {
        this.damagedQuantity = damagedQuantity;
    }

    public int getUsableQuantity() {
        return usableQuantity;
    }

    public void setUsableQuantity(int usableQuantity) {
        this.usableQuantity = usableQuantity;
    }

    public IssueTag getIssueTag() {
        return issueTag;
    }

    public void setIssueTag(IssueTag issueTag) {
        this.issueTag = issueTag;
    }
}
