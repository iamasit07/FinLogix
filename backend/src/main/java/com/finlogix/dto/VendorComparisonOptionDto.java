package com.finlogix.dto;

import com.finlogix.enums.ReliabilityStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Ranked supplier quote option for a shortfall product with quality-adjusted effective unit cost.
 */
public class VendorComparisonOptionDto {

    private final UUID productId;
    private final String skuCode;
    private final String productName;
    private final UUID vendorId;
    private final String legalName;
    private final BigDecimal quotedUnitPrice;
    private final int leadTimeDays;
    private final BigDecimal onTimeRatePct;
    private final BigDecimal defectRatePct;
    private final BigDecimal avgLateDays;
    private final ReliabilityStatus reliabilityStatus;
    private final BigDecimal effectiveUnitCost;
    private boolean recommended;
    private boolean requiresOwnerApproval;

    public VendorComparisonOptionDto(UUID productId,
                                     String skuCode,
                                     String productName,
                                     UUID vendorId,
                                     String legalName,
                                     BigDecimal quotedUnitPrice,
                                     int leadTimeDays,
                                     BigDecimal onTimeRatePct,
                                     BigDecimal defectRatePct,
                                     BigDecimal avgLateDays,
                                     ReliabilityStatus reliabilityStatus,
                                     BigDecimal effectiveUnitCost,
                                     boolean recommended,
                                     boolean requiresOwnerApproval) {
        this.productId = productId;
        this.skuCode = skuCode;
        this.productName = productName;
        this.vendorId = vendorId;
        this.legalName = legalName;
        this.quotedUnitPrice = quotedUnitPrice;
        this.leadTimeDays = leadTimeDays;
        this.onTimeRatePct = onTimeRatePct;
        this.defectRatePct = defectRatePct;
        this.avgLateDays = avgLateDays;
        this.reliabilityStatus = reliabilityStatus;
        this.effectiveUnitCost = effectiveUnitCost;
        this.recommended = recommended;
        this.requiresOwnerApproval = requiresOwnerApproval;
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

    public UUID getVendorId() {
        return vendorId;
    }

    public String getLegalName() {
        return legalName;
    }

    public BigDecimal getQuotedUnitPrice() {
        return quotedUnitPrice;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public BigDecimal getOnTimeRatePct() {
        return onTimeRatePct;
    }

    public BigDecimal getDefectRatePct() {
        return defectRatePct;
    }

    public BigDecimal getAvgLateDays() {
        return avgLateDays;
    }

    public ReliabilityStatus getReliabilityStatus() {
        return reliabilityStatus;
    }

    public BigDecimal getEffectiveUnitCost() {
        return effectiveUnitCost;
    }

    public boolean isRecommended() {
        return recommended;
    }

    public void setRecommended(boolean recommended) {
        this.recommended = recommended;
    }

    public boolean isRequiresOwnerApproval() {
        return requiresOwnerApproval;
    }

    public void setRequiresOwnerApproval(boolean requiresOwnerApproval) {
        this.requiresOwnerApproval = requiresOwnerApproval;
    }
}
