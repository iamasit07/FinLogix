package com.finlogix.authpolicy.dto;

import com.finlogix.authpolicy.entity.ShopPolicyEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing the singleton {@code shop_policies} configuration.
 */
public record ShopPolicyResponse(
        UUID policyId,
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

    public static ShopPolicyResponse from(ShopPolicyEntity policy) {
        return new ShopPolicyResponse(policy.getPolicyId(), policy.getShopName(), policy.getShopGstin(),
                policy.getShopAddress(), policy.getCurrency(), policy.getPoApprovalLimit(), policy.getMaxDiscountPct(),
                policy.getPriceSpikeAlertPct(), policy.getMinAcceptableMarginPct(), policy.getMaxVendorDefectPct(),
                policy.getMinVendorOntimePct(), policy.getUpdatedBy(), policy.getUpdatedAt());
    }
}
