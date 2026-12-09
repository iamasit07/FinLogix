package com.finlogix.sales.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Line item input for creating a Sales Order.
 */
public record CreateSalesOrderItemRequest(
        @NotNull UUID productId,
        @NotNull @Positive Integer quantity,
        BigDecimal unitSellingPrice) {
}
