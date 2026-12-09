package com.finlogix.common.dto.internal;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Internal snapshot of the singleton {@code shop_policies} row returned by
 * {@code auth-policy-service} via {@code GET /internal/v1/policy}.
 */
public record InternalPolicySnapshotDto(
        UUID policyId,
        String shopName,
        String shopGstin,
        String currency,
        BigDecimal poApprovalLimit,
        BigDecimal maxDiscountPct,
        BigDecimal priceSpikeAlertPct,
        BigDecimal minAcceptableMarginPct,
        BigDecimal maxVendorDefectPct,
        BigDecimal minVendorOntimePct,
        UUID updatedBy,
        OffsetDateTime updatedAt) {
}
