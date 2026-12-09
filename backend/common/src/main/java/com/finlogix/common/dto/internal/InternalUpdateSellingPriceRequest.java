package com.finlogix.common.dto.internal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Selling price update request sent from {@code governance-service} to
 * {@code PATCH /internal/v1/products/{productId}/selling-price}.
 */
public record InternalUpdateSellingPriceRequest(
        @NotNull @DecimalMin("0.01") BigDecimal newSellingPrice,
        @NotNull UUID actorId) {
}
