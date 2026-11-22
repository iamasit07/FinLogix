package com.northstarcoders.finlogix.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ShopPolicy {
    private short policyId = 1;
    private String shopName;
    private String shopGstin;
    private BigDecimal poApprovalLimit;
    private BigDecimal maxDiscountPercent;
    private BigDecimal priceSpikeAlertPercent;
    private BigDecimal maxVendorDefectPercent;
    private BigDecimal minVendorOntimePercent;
    private Long updatedBy;
    private LocalDateTime updatedAt;

    public short getPolicyId() {
        return policyId;
    }

    public void setPolicyId(short policyId) {
        this.policyId = policyId;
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

    public BigDecimal getPoApprovalLimit() {
        return poApprovalLimit;
    }

    public void setPoApprovalLimit(BigDecimal poApprovalLimit) {
        this.poApprovalLimit = poApprovalLimit;
    }

    public BigDecimal getMaxDiscountPercent() {
        return maxDiscountPercent;
    }

    public void setMaxDiscountPercent(BigDecimal maxDiscountPercent) {
        this.maxDiscountPercent = maxDiscountPercent;
    }

    public BigDecimal getPriceSpikeAlertPercent() {
        return priceSpikeAlertPercent;
    }

    public void setPriceSpikeAlertPercent(BigDecimal priceSpikeAlertPercent) {
        this.priceSpikeAlertPercent = priceSpikeAlertPercent;
    }

    public BigDecimal getMaxVendorDefectPercent() {
        return maxVendorDefectPercent;
    }

    public void setMaxVendorDefectPercent(BigDecimal maxVendorDefectPercent) {
        this.maxVendorDefectPercent = maxVendorDefectPercent;
    }

    public BigDecimal getMinVendorOntimePercent() {
        return minVendorOntimePercent;
    }

    public void setMinVendorOntimePercent(BigDecimal minVendorOntimePercent) {
        this.minVendorOntimePercent = minVendorOntimePercent;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy) {
        this.updatedBy = updatedBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
