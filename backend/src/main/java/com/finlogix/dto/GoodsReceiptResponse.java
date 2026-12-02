package com.finlogix.dto;

import com.finlogix.beans.GoodsReceipt;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Goods Receipt Note (GRN).
 */
public class GoodsReceiptResponse {

    private final UUID receiptId;
    private final UUID poId;
    private final UUID receivedBy;
    private final String receiptRefNumber;
    private final String documentUrl;
    private final LocalDate actualReceivedDate;
    private final int delayDays;
    private final String remarks;
    private final OffsetDateTime createdAt;
    private final List<GoodsReceiptItemResponse> items;

    public GoodsReceiptResponse(UUID receiptId,
                                UUID poId,
                                UUID receivedBy,
                                String receiptRefNumber,
                                String documentUrl,
                                LocalDate actualReceivedDate,
                                int delayDays,
                                String remarks,
                                OffsetDateTime createdAt,
                                List<GoodsReceiptItemResponse> items) {
        this.receiptId = receiptId;
        this.poId = poId;
        this.receivedBy = receivedBy;
        this.receiptRefNumber = receiptRefNumber;
        this.documentUrl = documentUrl;
        this.actualReceivedDate = actualReceivedDate;
        this.delayDays = delayDays;
        this.remarks = remarks;
        this.createdAt = createdAt;
        this.items = List.copyOf(items);
    }

    public static GoodsReceiptResponse from(GoodsReceipt gr) {
        List<GoodsReceiptItemResponse> itemResponses = gr.getItems() == null
                ? List.of()
                : gr.getItems().stream().map(GoodsReceiptItemResponse::from).toList();
        return new GoodsReceiptResponse(
                gr.getReceiptId(),
                gr.getPoId(),
                gr.getReceivedBy(),
                gr.getReceiptRefNumber(),
                gr.getDocumentUrl(),
                gr.getActualReceivedDate(),
                gr.getDelayDays(),
                gr.getRemarks(),
                gr.getCreatedAt(),
                itemResponses
        );
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public UUID getPoId() {
        return poId;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public String getReceiptRefNumber() {
        return receiptRefNumber;
    }

    public String getDocumentUrl() {
        return documentUrl;
    }

    public LocalDate getActualReceivedDate() {
        return actualReceivedDate;
    }

    public int getDelayDays() {
        return delayDays;
    }

    public String getRemarks() {
        return remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<GoodsReceiptItemResponse> getItems() {
        return items;
    }
}
