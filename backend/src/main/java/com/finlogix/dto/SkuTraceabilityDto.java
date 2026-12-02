package com.finlogix.dto;

import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.SalesOrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * End-to-end SKU traceability ledger across Purchase Orders, Goods Receipts, and Sales Orders.
 */
public class SkuTraceabilityDto {

    private final UUID productId;
    private final String skuCode;
    private final String productName;
    private final String brand;
    private final String sportCategory;
    private final String sizeSpec;
    private final String unitOfMeasure;
    private final int availableQty;
    private final int safetyBuffer;
    private final int reorderPoint;
    private final BigDecimal landedCost;
    private final BigDecimal sellingPrice;
    private final BigDecimal unitMarginPct;
    private final BigDecimal lockedCapital;
    private final boolean lowStock;
    private final boolean active;
    private final List<PurchaseTraceEntry> purchaseHistory;
    private final List<GoodsReceiptTraceEntry> goodsReceiptHistory;
    private final List<SalesTraceEntry> salesHistory;

    public SkuTraceabilityDto(UUID productId,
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
        this.productId = productId;
        this.skuCode = skuCode;
        this.productName = productName;
        this.brand = brand;
        this.sportCategory = sportCategory;
        this.sizeSpec = sizeSpec;
        this.unitOfMeasure = unitOfMeasure;
        this.availableQty = availableQty;
        this.safetyBuffer = safetyBuffer;
        this.reorderPoint = reorderPoint;
        this.landedCost = landedCost;
        this.sellingPrice = sellingPrice;
        this.unitMarginPct = unitMarginPct;
        this.lockedCapital = lockedCapital;
        this.lowStock = lowStock;
        this.active = active;
        this.purchaseHistory = purchaseHistory == null ? List.of() : List.copyOf(purchaseHistory);
        this.goodsReceiptHistory = goodsReceiptHistory == null ? List.of() : List.copyOf(goodsReceiptHistory);
        this.salesHistory = salesHistory == null ? List.of() : List.copyOf(salesHistory);
    }

    public UUID getProductId() {
        return productId;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public String getProductName() {
        return productName;
    }

    public String getBrand() {
        return brand;
    }

    public String getSportCategory() {
        return sportCategory;
    }

    public String getSizeSpec() {
        return sizeSpec;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public int getAvailableQty() {
        return availableQty;
    }

    public int getSafetyBuffer() {
        return safetyBuffer;
    }

    public int getReorderPoint() {
        return reorderPoint;
    }

    public BigDecimal getLandedCost() {
        return landedCost;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public BigDecimal getUnitMarginPct() {
        return unitMarginPct;
    }

    public BigDecimal getLockedCapital() {
        return lockedCapital;
    }

    public boolean isLowStock() {
        return lowStock;
    }

    public boolean isActive() {
        return active;
    }

    public List<PurchaseTraceEntry> getPurchaseHistory() {
        return purchaseHistory;
    }

    public List<GoodsReceiptTraceEntry> getGoodsReceiptHistory() {
        return goodsReceiptHistory;
    }

    public List<SalesTraceEntry> getSalesHistory() {
        return salesHistory;
    }

    public static class PurchaseTraceEntry {
        private final UUID poId;
        private final String poNumber;
        private final PurchaseOrderStatus status;
        private final UUID vendorId;
        private final String vendorName;
        private final int orderedQty;
        private final BigDecimal unitPrice;
        private final BigDecimal baselinePrice;
        private final BigDecimal lineTotal;
        private final OffsetDateTime createdAt;

        public PurchaseTraceEntry(UUID poId,
                                  String poNumber,
                                  PurchaseOrderStatus status,
                                  UUID vendorId,
                                  String vendorName,
                                  int orderedQty,
                                  BigDecimal unitPrice,
                                  BigDecimal baselinePrice,
                                  BigDecimal lineTotal,
                                  OffsetDateTime createdAt) {
            this.poId = poId;
            this.poNumber = poNumber;
            this.status = status;
            this.vendorId = vendorId;
            this.vendorName = vendorName;
            this.orderedQty = orderedQty;
            this.unitPrice = unitPrice;
            this.baselinePrice = baselinePrice;
            this.lineTotal = lineTotal;
            this.createdAt = createdAt;
        }

        public UUID getPoId() {
            return poId;
        }

        public String getPoNumber() {
            return poNumber;
        }

        public PurchaseOrderStatus getStatus() {
            return status;
        }

        public UUID getVendorId() {
            return vendorId;
        }

        public String getVendorName() {
            return vendorName;
        }

        public int getOrderedQty() {
            return orderedQty;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public BigDecimal getBaselinePrice() {
            return baselinePrice;
        }

        public BigDecimal getLineTotal() {
            return lineTotal;
        }

        public OffsetDateTime getCreatedAt() {
            return createdAt;
        }
    }

    public static class GoodsReceiptTraceEntry {
        private final UUID receiptId;
        private final String receiptRefNumber;
        private final UUID poId;
        private final String poNumber;
        private final String vendorName;
        private final LocalDate actualReceivedDate;
        private final int delayDays;
        private final int receivedQty;
        private final int damagedQty;
        private final int usableQty;
        private final GoodsReceiptIssueTag issueTag;
        private final OffsetDateTime createdAt;

        public GoodsReceiptTraceEntry(UUID receiptId,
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
            this.receiptId = receiptId;
            this.receiptRefNumber = receiptRefNumber;
            this.poId = poId;
            this.poNumber = poNumber;
            this.vendorName = vendorName;
            this.actualReceivedDate = actualReceivedDate;
            this.delayDays = delayDays;
            this.receivedQty = receivedQty;
            this.damagedQty = damagedQty;
            this.usableQty = usableQty;
            this.issueTag = issueTag;
            this.createdAt = createdAt;
        }

        public UUID getReceiptId() {
            return receiptId;
        }

        public String getReceiptRefNumber() {
            return receiptRefNumber;
        }

        public UUID getPoId() {
            return poId;
        }

        public String getPoNumber() {
            return poNumber;
        }

        public String getVendorName() {
            return vendorName;
        }

        public LocalDate getActualReceivedDate() {
            return actualReceivedDate;
        }

        public int getDelayDays() {
            return delayDays;
        }

        public int getReceivedQty() {
            return receivedQty;
        }

        public int getDamagedQty() {
            return damagedQty;
        }

        public int getUsableQty() {
            return usableQty;
        }

        public GoodsReceiptIssueTag getIssueTag() {
            return issueTag;
        }

        public OffsetDateTime getCreatedAt() {
            return createdAt;
        }
    }

    public static class SalesTraceEntry {
        private final UUID orderId;
        private final String orderNumber;
        private final SalesOrderStatus status;
        private final UUID customerId;
        private final String customerName;
        private final int quantity;
        private final BigDecimal unitSellingPrice;
        private final BigDecimal unitCostSnapshot;
        private final BigDecimal lineTotal;
        private final OffsetDateTime createdAt;

        public SalesTraceEntry(UUID orderId,
                               String orderNumber,
                               SalesOrderStatus status,
                               UUID customerId,
                               String customerName,
                               int quantity,
                               BigDecimal unitSellingPrice,
                               BigDecimal unitCostSnapshot,
                               BigDecimal lineTotal,
                               OffsetDateTime createdAt) {
            this.orderId = orderId;
            this.orderNumber = orderNumber;
            this.status = status;
            this.customerId = customerId;
            this.customerName = customerName;
            this.quantity = quantity;
            this.unitSellingPrice = unitSellingPrice;
            this.unitCostSnapshot = unitCostSnapshot;
            this.lineTotal = lineTotal;
            this.createdAt = createdAt;
        }

        public UUID getOrderId() {
            return orderId;
        }

        public String getOrderNumber() {
            return orderNumber;
        }

        public SalesOrderStatus getStatus() {
            return status;
        }

        public UUID getCustomerId() {
            return customerId;
        }

        public String getCustomerName() {
            return customerName;
        }

        public int getQuantity() {
            return quantity;
        }

        public BigDecimal getUnitSellingPrice() {
            return unitSellingPrice;
        }

        public BigDecimal getUnitCostSnapshot() {
            return unitCostSnapshot;
        }

        public BigDecimal getLineTotal() {
            return lineTotal;
        }

        public OffsetDateTime getCreatedAt() {
            return createdAt;
        }
    }
}
