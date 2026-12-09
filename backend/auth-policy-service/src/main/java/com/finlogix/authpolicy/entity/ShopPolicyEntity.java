package com.finlogix.authpolicy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to the singleton {@code shop_policies} table
 * ({@code is_singleton = TRUE}).
 */
@Entity
@Table(name = "shop_policies")
public class ShopPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "policy_id", nullable = false, updatable = false)
    private UUID policyId;

    @Column(name = "is_singleton", nullable = false, unique = true)
    private boolean isSingleton = true;

    @Column(name = "shop_name", nullable = false, length = 150)
    private String shopName;

    @Column(name = "shop_gstin", nullable = false, length = 15)
    private String shopGstin;

    @Column(name = "shop_address", columnDefinition = "TEXT")
    private String shopAddress;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "po_approval_limit", nullable = false, precision = 12, scale = 2)
    private BigDecimal poApprovalLimit;

    @Column(name = "max_discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxDiscountPct;

    @Column(name = "price_spike_alert_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal priceSpikeAlertPct;

    @Column(name = "min_acceptable_margin_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal minAcceptableMarginPct;

    @Column(name = "max_vendor_defect_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxVendorDefectPct;

    @Column(name = "min_vendor_ontime_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal minVendorOntimePct;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public ShopPolicyEntity() {
    }

    @PrePersist
    void prePersist() {
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    public UUID getPolicyId() {
        return policyId;
    }

    public void setPolicyId(UUID policyId) {
        this.policyId = policyId;
    }

    public boolean isSingleton() {
        return isSingleton;
    }

    public void setSingleton(boolean singleton) {
        isSingleton = singleton;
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
        if (!(o instanceof ShopPolicyEntity that)) {
            return false;
        }
        return policyId != null && Objects.equals(policyId, that.policyId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
