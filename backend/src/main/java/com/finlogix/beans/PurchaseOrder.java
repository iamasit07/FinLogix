package com.finlogix.beans;

import com.finlogix.enums.PurchaseOrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code purchase_orders} and its {@code purchase_order_items}.
 */
public class PurchaseOrder {

    private UUID poId;
    private String poNumber;
    private UUID vendorId;
    private UUID createdBy;
    private UUID approvedBy;
    private PurchaseOrderStatus status = PurchaseOrderStatus.PENDING_APPROVAL;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private LocalDate expectedDeliveryDate;
    private boolean riskyVendorOrder;
    private String cancelReason;
    private OffsetDateTime createdAt;
    private List<PurchaseOrderItem> items = new ArrayList<>();

    public PurchaseOrder() {
    }

    public PurchaseOrder(UUID poId,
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
                         List<PurchaseOrderItem> items) {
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
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public UUID getPoId() {
        return poId;
    }

    public void setPoId(UUID poId) {
        this.poId = poId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(UUID approvedBy) {
        this.approvedBy = approvedBy;
    }

    public PurchaseOrderStatus getStatus() {
        return status;
    }

    public void setStatus(PurchaseOrderStatus status) {
        this.status = status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) {
        this.expectedDeliveryDate = expectedDeliveryDate;
    }

    public boolean isRiskyVendorOrder() {
        return riskyVendorOrder;
    }

    public void setRiskyVendorOrder(boolean riskyVendorOrder) {
        this.riskyVendorOrder = riskyVendorOrder;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<PurchaseOrderItem> getItems() {
        return items;
    }

    public void setItems(List<PurchaseOrderItem> items) {
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PurchaseOrder that)) {
            return false;
        }
        return Objects.equals(poId, that.poId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(poId);
    }
}
