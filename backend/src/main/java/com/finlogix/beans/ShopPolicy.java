package com.finlogix.beans;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to the singleton {@code shop_policies} table.
 */
public class ShopPolicy {

    private UUID policyId;
    private boolean singleton = true;
    private String shopName;
    private String shopGstin;
    private String shopAddress;
    private String currency;
    private BigDecimal poApprovalLimit;
    private BigDecimal maxDiscountPct;
    private BigDecimal priceSpikeAlertPct;
    private BigDecimal minAcceptableMarginPct;
    private BigDecimal maxVendorDefectPct;
    private BigDecimal minVendorOntimePct;
    private UUID updatedBy;
    private OffsetDateTime updatedAt;

    public ShopPolicy() {
    }

    public ShopPolicy(UUID policyId,
                      boolean singleton,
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
        this.singleton = singleton;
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

    public UUID getPolicyId() {
        return policyId;
    }

    public void setPolicyId(UUID policyId) {
        this.policyId = policyId;
    }

    public boolean isSingleton() {
        return singleton;
    }

    public void setSingleton(boolean singleton) {
        this.singleton = singleton;
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getShopGstin() {
        return shopGstin;
    }

    public void setShopGstin(String shopGstin) {
        this.shopGstin = shopGstin;
    }

    public String getShopAddress() {
        return shopAddress;
    }

    public void setShopAddress(String shopAddress) {
        this.shopAddress = shopAddress;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getPoApprovalLimit() {
        return poApprovalLimit;
    }

    public void setPoApprovalLimit(BigDecimal poApprovalLimit) {
        this.poApprovalLimit = poApprovalLimit;
    }

    public BigDecimal getMaxDiscountPct() {
        return maxDiscountPct;
    }

    public void setMaxDiscountPct(BigDecimal maxDiscountPct) {
        this.maxDiscountPct = maxDiscountPct;
    }

    public BigDecimal getPriceSpikeAlertPct() {
        return priceSpikeAlertPct;
    }

    public void setPriceSpikeAlertPct(BigDecimal priceSpikeAlertPct) {
        this.priceSpikeAlertPct = priceSpikeAlertPct;
    }

    public BigDecimal getMinAcceptableMarginPct() {
        return minAcceptableMarginPct;
    }

    public void setMinAcceptableMarginPct(BigDecimal minAcceptableMarginPct) {
        this.minAcceptableMarginPct = minAcceptableMarginPct;
    }

    public BigDecimal getMaxVendorDefectPct() {
        return maxVendorDefectPct;
    }

    public void setMaxVendorDefectPct(BigDecimal maxVendorDefectPct) {
        this.maxVendorDefectPct = maxVendorDefectPct;
    }

    public BigDecimal getMinVendorOntimePct() {
        return minVendorOntimePct;
    }

    public void setMinVendorOntimePct(BigDecimal minVendorOntimePct) {
        this.minVendorOntimePct = minVendorOntimePct;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(UUID updatedBy) {
        this.updatedBy = updatedBy;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ShopPolicy that)) {
            return false;
        }
        return Objects.equals(policyId, that.policyId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(policyId);
    }

    @Override
    public String toString() {
        return "ShopPolicy{" +
                "policyId=" + policyId +
                ", singleton=" + singleton +
                ", shopName='" + shopName + '\'' +
                ", shopGstin='" + shopGstin + '\'' +
                ", currency='" + currency + '\'' +
                ", poApprovalLimit=" + poApprovalLimit +
                ", maxDiscountPct=" + maxDiscountPct +
                ", priceSpikeAlertPct=" + priceSpikeAlertPct +
                ", minAcceptableMarginPct=" + minAcceptableMarginPct +
                ", maxVendorDefectPct=" + maxVendorDefectPct +
                ", minVendorOntimePct=" + minVendorOntimePct +
                ", updatedBy=" + updatedBy +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
