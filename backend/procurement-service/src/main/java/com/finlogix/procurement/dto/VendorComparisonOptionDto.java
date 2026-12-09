package com.finlogix.procurement.dto;

import com.finlogix.common.enums.ReliabilityStatus;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Ranked supplier quote option for a shortfall product with quality-adjusted
 * effective unit cost.
 */
public record VendorComparisonOptionDto(
        UUID productId,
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
}
