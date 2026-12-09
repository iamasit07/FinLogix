package com.finlogix.analytics.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only SKU-level unit economics and locked working-capital metrics (also
 * backing RFC-4180 CSV export).
 */
public record SkuUnitEconomicsDto(
        UUID productId,
        String skuCode,
        String productName,
        String sportCategory,
        int availableQty,
        int reorderPoint,
        BigDecimal landedCost,
        BigDecimal sellingPrice,
        BigDecimal unitMarginPct,
        BigDecimal lockedCapital,
        BigDecimal catalogValue,
        boolean lowStock,
        boolean active) {
}
