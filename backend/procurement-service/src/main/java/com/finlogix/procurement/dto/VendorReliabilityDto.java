package com.finlogix.procurement.dto;

import com.finlogix.common.enums.ReliabilityStatus;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Scorecard DTO mapped from the PostgreSQL {@code v_vendor_reliability} view.
 */
public record VendorReliabilityDto(
        UUID vendorId,
        String legalName,
        long deliveredOrders,
        BigDecimal avgLateDays,
        BigDecimal onTimeRatePct,
        BigDecimal defectRatePct,
        BigDecimal totalDamageLossInr,
        ReliabilityStatus reliabilityStatus) {
}
