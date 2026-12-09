package com.finlogix.analytics.dto;

import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.SalesOrderStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * End-to-end SKU traceability ledger across Purchase Orders, Goods Receipts,
 * and Sales Orders.
 */
public record SkuTraceabilityDto(
        UUID productId,
        String skuCode,
        String productName,
        String brand,
        String sportCategory,
        String sizeSpec,
        String unitOfMeasure,
        int availableQty,
        int safetyBuffer,
        int reorderPoint,
        BigDecimal landedCost,
        BigDecimal sellingPrice,
        BigDecimal unitMarginPct,
        BigDecimal lockedCapital,
        boolean lowStock,
        boolean active,
        List<PurchaseTraceEntry> purchaseHistory,
        List<GoodsReceiptTraceEntry> goodsReceiptHistory,
        List<SalesTraceEntry> salesHistory) {

    public SkuTraceabilityDto {
        purchaseHistory = purchaseHistory == null ? List.of() : List.copyOf(purchaseHistory);
        goodsReceiptHistory = goodsReceiptHistory == null ? List.of() : List.copyOf(goodsReceiptHistory);
        salesHistory = salesHistory == null ? List.of() : List.copyOf(salesHistory);
    }

    public record PurchaseTraceEntry(
            UUID poId,
            String poNumber,
            PurchaseOrderStatus status,
            UUID vendorId,
            String vendorName,
            int orderedQty,
            BigDecimal unitPrice,
            BigDecimal baselinePrice,
            BigDecimal lineTotal,
            OffsetDateTime createdAt) {
    }

    public record GoodsReceiptTraceEntry(
            UUID receiptId,
            String receiptRefNumber,
            UUID poId,
            String poNumber,
            String vendorName,
            LocalDate actualReceivedDate,
            int delayDays,
            int receivedQty,
            int damagedQty,
            int usableQty,
            GoodsReceiptIssueTag issueTag,
            OffsetDateTime createdAt) {
    }

    public record SalesTraceEntry(
            UUID orderId,
            String orderNumber,
            SalesOrderStatus status,
            UUID customerId,
            String customerName,
            int quantity,
            BigDecimal unitSellingPrice,
            BigDecimal unitCostSnapshot,
            BigDecimal lineTotal,
            OffsetDateTime createdAt) {
    }
}
