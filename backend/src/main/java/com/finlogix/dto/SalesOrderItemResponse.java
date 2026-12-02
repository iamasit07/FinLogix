package com.finlogix.dto;

import com.finlogix.beans.SalesOrderItem;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response DTO representing a Sales Order line item.
 */
public class SalesOrderItemResponse {

    private final UUID orderItemId;
    private final UUID productId;
    private final int quantity;
    private final BigDecimal unitSellingPrice;
    private final BigDecimal unitCostSnapshot;
    private final BigDecimal lineTotal;

    public SalesOrderItemResponse(UUID orderItemId,
                                  UUID productId,
                                  int quantity,
                                  BigDecimal unitSellingPrice,
                                  BigDecimal unitCostSnapshot,
                                  BigDecimal lineTotal) {
        this.orderItemId = orderItemId;
        this.productId = productId;
        this.quantity = quantity;
        this.unitSellingPrice = unitSellingPrice;
        this.unitCostSnapshot = unitCostSnapshot;
        this.lineTotal = lineTotal;
    }

    public static SalesOrderItemResponse from(SalesOrderItem item) {
        return new SalesOrderItemResponse(
                item.getOrderItemId(),
                item.getProductId(),
                item.getQuantity(),
                item.getUnitSellingPrice(),
                item.getUnitCostSnapshot(),
                item.getLineTotal()
        );
    }

    public UUID getOrderItemId() {
        return orderItemId;
    }

    public UUID getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitSellingPrice() {
        return unitSellingPrice;
    }

    public BigDecimal getUnitCostSnapshot() {
        return unitCostSnapshot;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
