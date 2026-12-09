package com.finlogix.procurement.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Line item input for creating a Purchase Order.
 */
public record CreatePurchaseOrderItemRequest(
        @NotNull UUID productId,
        @Positive int orderedQty,
        @NotNull BigDecimal unitPrice,
        BigDecimal baselinePrice) {
}
