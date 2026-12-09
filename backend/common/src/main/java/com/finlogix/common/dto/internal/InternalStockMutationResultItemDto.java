package com.finlogix.common.dto.internal;

import java.util.UUID;

/**
 * Per-product stock mutation result returned by {@code inventory-service}.
 */
public record InternalStockMutationResultItemDto(
        UUID productId,
        String skuCode,
        String productName,
        int previousAvailableQty,
        int newAvailableQty,
        int reorderPoint,
        boolean belowReorderPoint) {
}
