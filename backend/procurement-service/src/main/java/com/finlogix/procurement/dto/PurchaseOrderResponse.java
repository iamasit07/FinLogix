package com.finlogix.procurement.dto;

import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.procurement.entity.PurchaseOrderEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Purchase Order and its line items.
 */
public record PurchaseOrderResponse(
        UUID poId,
        String poNumber,
        UUID vendorId,
        UUID createdBy,
        UUID approvedBy,
        PurchaseOrderStatus status,
        BigDecimal totalAmount,
        LocalDate expectedDeliveryDate,
        boolean riskyVendorOrder,
        String cancelReason,
        OffsetDateTime createdAt,
        List<PurchaseOrderItemResponse> items) {

    public PurchaseOrderResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static PurchaseOrderResponse from(PurchaseOrderEntity po) {
        List<PurchaseOrderItemResponse> itemResponses = po.getItems() == null
                ? List.of()
                : po.getItems().stream().map(PurchaseOrderItemResponse::from).toList();
        return new PurchaseOrderResponse(
                po.getPoId(),
                po.getPoNumber(),
                po.getVendorId(),
                po.getCreatedBy(),
                po.getApprovedBy(),
                po.getStatus(),
                po.getTotalAmount(),
                po.getExpectedDeliveryDate(),
                po.isRiskyVendorOrder(),
                po.getCancelReason(),
                po.getCreatedAt(),
                itemResponses);
    }
}
