package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Low-stock SKU summary bundled with ranked vendor procurement options.
 */
public class ShortfallItemDto {

    private final UUID productId;
    private final String skuCode;
    private final String productName;
    private final String sportCategory;
    private final int availableQty;
    private final int safetyBuffer;
    private final int reorderPoint;
    private final int deficitQty;
    private final BigDecimal landedCost;
    private final List<VendorComparisonOptionDto> vendorOptions;

    public ShortfallItemDto(UUID productId,
                            String skuCode,
                            String productName,
                            String sportCategory,
                            int availableQty,
                            int safetyBuffer,
                            int reorderPoint,
                            int deficitQty,
                            BigDecimal landedCost,
                            List<VendorComparisonOptionDto> vendorOptions) {
        this.productId = productId;
        this.skuCode = skuCode;
        this.productName = productName;
        this.sportCategory = sportCategory;
        this.availableQty = availableQty;
        this.safetyBuffer = safetyBuffer;
        this.reorderPoint = reorderPoint;
        this.deficitQty = deficitQty;
        this.landedCost = landedCost;
        this.vendorOptions = List.copyOf(vendorOptions);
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

    public int getSafetyBuffer() {
        return safetyBuffer;
    }

    public int getReorderPoint() {
        return reorderPoint;
    }

    public int getDeficitQty() {
        return deficitQty;
    }

    public BigDecimal getLandedCost() {
        return landedCost;
    }

    public List<VendorComparisonOptionDto> getVendorOptions() {
        return vendorOptions;
    }
}
