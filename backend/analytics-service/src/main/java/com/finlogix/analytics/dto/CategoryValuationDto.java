package com.finlogix.analytics.dto;

import java.math.BigDecimal;

/**
 * Read-only inventory valuation breakdown grouped by sport category.
 */
public record CategoryValuationDto(
        String sportCategory,
        long productCount,
        long totalUnits,
        BigDecimal landedValue,
        BigDecimal catalogValue,
        BigDecimal embeddedProfit,
        BigDecimal categoryMarginPct) {
}
