package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Request DTO for updating the singleton {@code shop_policies} configuration.
 */
public class UpdateShopPolicyRequest {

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

    public UpdateShopPolicyRequest() {
    }

    public UpdateShopPolicyRequest(String shopName,
                                   String shopGstin,
                                   String shopAddress,
                                   String currency,
                                   BigDecimal poApprovalLimit,
                                   BigDecimal maxDiscountPct,
                                   BigDecimal priceSpikeAlertPct,
                                   BigDecimal minAcceptableMarginPct,
                                   BigDecimal maxVendorDefectPct,
                                   BigDecimal minVendorOntimePct) {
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
}
