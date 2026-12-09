package com.finlogix.authpolicy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Request DTO for updating the singleton {@code shop_policies} configuration.
 */
public record UpdateShopPolicyRequest(
        @NotBlank String shopName,
        @NotBlank String shopGstin,
        String shopAddress,
        @NotBlank String currency,
        @NotNull BigDecimal poApprovalLimit,
        @NotNull BigDecimal maxDiscountPct,
        @NotNull BigDecimal priceSpikeAlertPct,
        @NotNull BigDecimal minAcceptableMarginPct,
        @NotNull BigDecimal maxVendorDefectPct,
        @NotNull BigDecimal minVendorOntimePct) {
}
