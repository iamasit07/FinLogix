package com.finlogix.dto;

import com.finlogix.beans.PurchaseOrder;
import com.finlogix.enums.PurchaseOrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Purchase Order and its line items.
 */
public class PurchaseOrderResponse {

    private final UUID poId;
    private final String poNumber;
    private final UUID vendorId;
    private final UUID createdBy;
    private final UUID approvedBy;
    private final PurchaseOrderStatus status;
    private final BigDecimal totalAmount;
    private final LocalDate expectedDeliveryDate;
    private final boolean riskyVendorOrder;
    private final String cancelReason;
    private final OffsetDateTime createdAt;
    private final List<PurchaseOrderItemResponse> items;

    public PurchaseOrderResponse(UUID poId,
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
        this.poId = poId;
        this.poNumber = poNumber;
        this.vendorId = vendorId;
        this.createdBy = createdBy;
        this.approvedBy = approvedBy;
        this.status = status;
        this.totalAmount = totalAmount;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.riskyVendorOrder = riskyVendorOrder;
        this.cancelReason = cancelReason;
        this.createdAt = createdAt;
        this.items = List.copyOf(items);
    }

    public static PurchaseOrderResponse from(PurchaseOrder po) {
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
                itemResponses
        );
    }

    public UUID getPoId() {
        return poId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public PurchaseOrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public boolean isRiskyVendorOrder() {
        return riskyVendorOrder;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<PurchaseOrderItemResponse> getItems() {
        return items;
    }
}
