package com.finlogix.common.dto.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Atomic sales stock deduction command sent from {@code sales-service} to
 * {@code POST /internal/v1/products/deduct-stock}.
 */
public record InternalDeductStockRequest(
        @NotNull UUID orderId,
        @NotNull UUID actorId,
        @NotEmpty List<@Valid InternalStockMutationItemDto> items) {

    public InternalDeductStockRequest {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
