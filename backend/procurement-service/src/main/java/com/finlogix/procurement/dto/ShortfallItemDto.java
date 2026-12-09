package com.finlogix.procurement.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Low-stock SKU summary bundled with ranked vendor procurement options.
 */
public record ShortfallItemDto(
        UUID productId,
        String skuCode,
        String productName,
        String sportCategory,
        int availableQty,
        int safetyBuffer,
        int reorderPoint,
        int deficitQty,
        BigDecimal landedCost,
        List<VendorComparisonOptionDto> vendorOptions) {

    public ShortfallItemDto {
        vendorOptions = vendorOptions == null ? List.of() : List.copyOf(vendorOptions);
    }
}
