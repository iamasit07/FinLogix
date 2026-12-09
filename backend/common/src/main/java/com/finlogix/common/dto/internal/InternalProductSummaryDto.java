package com.finlogix.common.dto.internal;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Internal product snapshot returned by {@code inventory-service} for single,
 * batch, and shortfall lookups.
 */
public record InternalProductSummaryDto(
        UUID productId,
        String skuCode,
        String productName,
        String sportCategory,
        String unitOfMeasure,
        int availableQty,
        int safetyBuffer,
        int reorderPoint,
        BigDecimal landedCost,
        BigDecimal sellingPrice,
        long version,
        boolean active) {
}
