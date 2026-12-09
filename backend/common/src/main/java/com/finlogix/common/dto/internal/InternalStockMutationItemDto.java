package com.finlogix.common.dto.internal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

/**
 * Single SKU stock increment or deduction delta passed to
 * {@code inventory-service}.
 */
public record InternalStockMutationItemDto(
        @NotNull UUID productId,
        @Positive int quantity) {
}
