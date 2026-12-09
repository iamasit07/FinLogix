package com.finlogix.governance.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Output metrics from simulating supply-chain cost inflation and defect
 * erosion.
 */
public record SupplyChainShockResponse(
        UUID productId,
        String skuCode,
        BigDecimal currentLandedCost,
        BigDecimal currentSellingPrice,
        BigDecimal inflatedCost,
        BigDecimal effectiveUnitCost,
        BigDecimal erodedMarginPct,
        BigDecimal recommendedSellingPrice) {
}
