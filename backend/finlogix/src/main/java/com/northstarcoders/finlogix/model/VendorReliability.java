package com.northstarcoders.finlogix.model;

import com.northstarcoders.finlogix.model.enums.ReliabilityStatus;

import java.math.BigDecimal;

public record VendorReliability(
        long vendorId,
        String legalName,
        long deliveredOrders,
        BigDecimal avgLateDays,
        BigDecimal onTimeRatePct,
        BigDecimal defectRatePct,
        BigDecimal totalDamageLossInr,
        ReliabilityStatus reliabilityStatus
) {
}
