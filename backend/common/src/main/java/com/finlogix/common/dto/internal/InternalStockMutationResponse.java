package com.finlogix.common.dto.internal;

import java.util.List;
import java.util.UUID;

/**
 * Stock mutation summary returned by {@code inventory-service} after
 * {@code receive-stock} or {@code deduct-stock}.
 */
public record InternalStockMutationResponse(
        UUID referenceId,
        List<InternalStockMutationResultItemDto> updatedProducts) {

    public InternalStockMutationResponse {
        updatedProducts = updatedProducts == null ? List.of() : List.copyOf(updatedProducts);
    }
}
