package com.finlogix.analytics.dto;

import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only B2B customer credit utilization and cumulative discount exposure
 * audit DTO.
 */
public record CustomerCreditAuditDto(
        UUID customerId,
        String companyName,
        CustomerType customerType,
        CustomerStatus status,
        BigDecimal creditLimit,
        BigDecimal openExposure,
        BigDecimal remainingHeadroom,
        BigDecimal utilizationPct,
        BigDecimal cumulativeDiscountGranted,
        long openOrderCount) {
}
