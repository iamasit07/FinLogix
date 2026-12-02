package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only SKU-level unit economics and locked working-capital metrics (also backing CSV export).
 */
public class SkuUnitEconomicsDto {

    private final UUID productId;
    private final String skuCode;
    private final String productName;
    private final String sportCategory;
    private final int availableQty;
    private final int reorderPoint;
    private final BigDecimal landedCost;
    private final BigDecimal sellingPrice;
    private final BigDecimal unitMarginPct;
    private final BigDecimal lockedCapital;
    private final BigDecimal catalogValue;
    private final boolean lowStock;
    private final boolean active;

    public SkuUnitEconomicsDto(UUID productId,
                               String skuCode,
                               String productName,
                               String sportCategory,
                               int availableQty,
                               int reorderPoint,
                               BigDecimal landedCost,
                               BigDecimal sellingPrice,
                               BigDecimal unitMarginPct,
                               BigDecimal lockedCapital,
                               BigDecimal catalogValue,
                               boolean lowStock,
                               boolean active) {
        this.productId = productId;
        this.skuCode = skuCode;
        this.productName = productName;
        this.sportCategory = sportCategory;
        this.availableQty = availableQty;
        this.reorderPoint = reorderPoint;
        this.landedCost = landedCost;
        this.sellingPrice = sellingPrice;
        this.unitMarginPct = unitMarginPct;
        this.lockedCapital = lockedCapital;
        this.catalogValue = catalogValue;
        this.lowStock = lowStock;
        this.active = active;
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

    public String getSportCategory() {
        return sportCategory;
    }

    public int getAvailableQty() {
        return availableQty;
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

    public BigDecimal getCatalogValue() {
        return catalogValue;
    }

    public boolean isLowStock() {
        return lowStock;
    }

    public boolean isActive() {
        return active;
    }
}
