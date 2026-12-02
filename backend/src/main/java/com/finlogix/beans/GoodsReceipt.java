package com.finlogix.beans;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code goods_receipts} and its {@code goods_receipt_items}.
 */
public class GoodsReceipt {

    private UUID receiptId;
    private UUID poId;
    private UUID receivedBy;
    private String receiptRefNumber;
    private String documentUrl;
    private LocalDate actualReceivedDate;
    private int delayDays;
    private String remarks;
    private OffsetDateTime createdAt;
    private List<GoodsReceiptItem> items = new ArrayList<>();

    public GoodsReceipt() {
    }

    public GoodsReceipt(UUID receiptId,
                        UUID poId,
                        UUID receivedBy,
                        String receiptRefNumber,
                        String documentUrl,
                        LocalDate actualReceivedDate,
                        int delayDays,
                        String remarks,
                        OffsetDateTime createdAt,
                        List<GoodsReceiptItem> items) {
        this.receiptId = receiptId;
        this.poId = poId;
        this.receivedBy = receivedBy;
        this.receiptRefNumber = receiptRefNumber;
        this.documentUrl = documentUrl;
        this.actualReceivedDate = actualReceivedDate;
        this.delayDays = delayDays;
        this.remarks = remarks;
        this.createdAt = createdAt;
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(UUID receiptId) {
        this.receiptId = receiptId;
    }

    public UUID getPoId() {
        return poId;
    }

    public void setPoId(UUID poId) {
        this.poId = poId;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public void setReceivedBy(UUID receivedBy) {
        this.receivedBy = receivedBy;
    }

    public String getReceiptRefNumber() {
        return receiptRefNumber;
    }

    public void setReceiptRefNumber(String receiptRefNumber) {
        this.receiptRefNumber = receiptRefNumber;
    }

    public String getDocumentUrl() {
        return documentUrl;
    }

    public void setDocumentUrl(String documentUrl) {
        this.documentUrl = documentUrl;
    }

    public LocalDate getActualReceivedDate() {
        return actualReceivedDate;
    }

    public void setActualReceivedDate(LocalDate actualReceivedDate) {
        this.actualReceivedDate = actualReceivedDate;
    }

    public int getDelayDays() {
        return delayDays;
    }

    public void setDelayDays(int delayDays) {
        this.delayDays = delayDays;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<GoodsReceiptItem> getItems() {
        return items;
    }

    public void setItems(List<GoodsReceiptItem> items) {
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GoodsReceipt that)) {
            return false;
        }
        return Objects.equals(receiptId, that.receiptId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(receiptId);
    }
}
