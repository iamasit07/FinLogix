package com.finlogix.dto;

import com.finlogix.beans.ShopPolicy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing the singleton {@code shop_policies} configuration.
 */
public class ShopPolicyResponse {

    private final UUID policyId;
    private final String shopName;
    private final String shopGstin;
    private final String shopAddress;
    private final String currency;
    private final BigDecimal poApprovalLimit;
    private final BigDecimal maxDiscountPct;
    private final BigDecimal priceSpikeAlertPct;
    private final BigDecimal minAcceptableMarginPct;
    private final BigDecimal maxVendorDefectPct;
    private final BigDecimal minVendorOntimePct;
    private final UUID updatedBy;
    private final OffsetDateTime updatedAt;

    public ShopPolicyResponse(UUID policyId,
                              String shopName,
                              String shopGstin,
                              String shopAddress,
                              String currency,
                              BigDecimal poApprovalLimit,
                              BigDecimal maxDiscountPct,
                              BigDecimal priceSpikeAlertPct,
                              BigDecimal minAcceptableMarginPct,
                              BigDecimal maxVendorDefectPct,
                              BigDecimal minVendorOntimePct,
                              UUID updatedBy,
                              OffsetDateTime updatedAt) {
        this.policyId = policyId;
        this.shopName = shopName;
        this.shopGstin = shopGstin;
        this.shopAddress = shopAddress;
        this.currency = currency;
        this.poApprovalLimit = poApprovalLimit;
        this.maxDiscountPct = maxDiscountPct;
        this.priceSpikeAlertPct = priceSpikeAlertPct;
        this.minAcceptableMarginPct = minAcceptableMarginPct;
        this.maxVendorDefectPct = maxVendorDefectPct;
        this.minVendorOntimePct = minVendorOntimePct;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public static ShopPolicyResponse from(ShopPolicy policy) {
        return new ShopPolicyResponse(
                policy.getPolicyId(),
                policy.getShopName(),
                policy.getShopGstin(),
                policy.getShopAddress(),
                policy.getCurrency(),
                policy.getPoApprovalLimit(),
                policy.getMaxDiscountPct(),
                policy.getPriceSpikeAlertPct(),
                policy.getMinAcceptableMarginPct(),
                policy.getMaxVendorDefectPct(),
                policy.getMinVendorOntimePct(),
                policy.getUpdatedBy(),
                policy.getUpdatedAt()
        );
    }

    public UUID getPolicyId() {
        return policyId;
    }

    public String getShopName() {
        return shopName;
    }

    public String getShopGstin() {
        return shopGstin;
    }

    public String getShopAddress() {
        return shopAddress;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getPoApprovalLimit() {
        return poApprovalLimit;
    }

    public BigDecimal getMaxDiscountPct() {
        return maxDiscountPct;
    }

    public BigDecimal getPriceSpikeAlertPct() {
        return priceSpikeAlertPct;
    }

    public BigDecimal getMinAcceptableMarginPct() {
        return minAcceptableMarginPct;
    }

    public BigDecimal getMaxVendorDefectPct() {
        return maxVendorDefectPct;
    }

    public BigDecimal getMinVendorOntimePct() {
        return minVendorOntimePct;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
