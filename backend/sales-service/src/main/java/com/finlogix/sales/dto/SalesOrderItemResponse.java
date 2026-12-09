package com.finlogix.sales.dto;

import com.finlogix.sales.entity.SalesOrderItemEntity;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response DTO representing a single Sales Order line item.
 */
public record SalesOrderItemResponse(
        UUID orderItemId,
        UUID productId,
        int quantity,
        BigDecimal unitSellingPrice,
        BigDecimal unitCostSnapshot,
        BigDecimal lineTotal) {

    public static SalesOrderItemResponse from(SalesOrderItemEntity entity) {
        return new SalesOrderItemResponse(
                entity.getOrderItemId(),
                entity.getProductId(),
                entity.getQuantity(),
                entity.getUnitSellingPrice(),
                entity.getUnitCostSnapshot(),
                entity.getLineTotal());
    }
}
