package com.finlogix.governance.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Input parameters for running a supplier-inflation and vendor-defect shock
 * simulation. Supports either product-based lookup via {@code productId} or
 * explicit baseline cost/price inputs when {@code productId} is omitted.
 */
public record SupplyChainShockRequest(
        UUID productId,
        @NotNull BigDecimal supplierInflationPct,
        @NotNull BigDecimal vendorDefectPct,
        BigDecimal currentLandedCost,
        BigDecimal currentSellingPrice) {

    public SupplyChainShockRequest(UUID productId, BigDecimal supplierInflationPct, BigDecimal vendorDefectPct) {
        this(productId, supplierInflationPct, vendorDefectPct, null, null);
    }
}
