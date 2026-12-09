package com.finlogix.analytics.dto;

import com.finlogix.common.enums.ReliabilityStatus;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only procurement spend concentration and reliability loss audit per
 * vendor.
 */
public record VendorSpendDto(
        UUID vendorId,
        String legalName,
        boolean active,
        long poCount,
        BigDecimal committedSpend,
        BigDecimal spendSharePct,
        long deliveredOrders,
        BigDecimal onTimeRatePct,
        BigDecimal defectRatePct,
        BigDecimal totalDamageLossInr,
        ReliabilityStatus reliabilityStatus) {
}
