package com.finlogix.governance.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Result DTO returned when repricing a SKU and closing its open price-spike
 * alerts.
 */
public record RepriceProductResponse(
        UUID productId,
        String skuCode,
        BigDecimal newSellingPrice,
        int resolvedAlertCount) {
}
