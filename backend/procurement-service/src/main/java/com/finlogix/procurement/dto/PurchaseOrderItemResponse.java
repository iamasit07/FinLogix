package com.finlogix.procurement.dto;

import com.finlogix.procurement.entity.PurchaseOrderItemEntity;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response DTO representing a Purchase Order line item including PostgreSQL
 * generated {@code lineTotal}.
 */
public record PurchaseOrderItemResponse(
        UUID poItemId,
        UUID productId,
        int orderedQty,
        BigDecimal unitPrice,
        BigDecimal baselinePrice,
        BigDecimal lineTotal) {

    public static PurchaseOrderItemResponse from(PurchaseOrderItemEntity item) {
        return new PurchaseOrderItemResponse(
                item.getPoItemId(),
                item.getProductId(),
                item.getOrderedQty(),
                item.getUnitPrice(),
                item.getBaselinePrice(),
                item.getLineTotal());
    }
}
