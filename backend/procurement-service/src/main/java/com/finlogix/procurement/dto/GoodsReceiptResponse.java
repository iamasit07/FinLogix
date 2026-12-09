package com.finlogix.procurement.dto;

import com.finlogix.procurement.entity.GoodsReceiptEntity;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Goods Receipt Note (GRN).
 */
public record GoodsReceiptResponse(
        UUID receiptId,
        UUID poId,
        UUID receivedBy,
        String receiptRefNumber,
        String documentUrl,
        LocalDate actualReceivedDate,
        int delayDays,
        String remarks,
        OffsetDateTime createdAt,
        List<GoodsReceiptItemResponse> items) {

    public GoodsReceiptResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static GoodsReceiptResponse from(GoodsReceiptEntity gr) {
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
                itemResponses);
    }
}
