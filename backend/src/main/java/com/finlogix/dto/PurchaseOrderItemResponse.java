package com.finlogix.dto;

import com.finlogix.beans.PurchaseOrderItem;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response DTO representing a Purchase Order line item.
 */
public class PurchaseOrderItemResponse {

    private final UUID poItemId;
    private final UUID productId;
    private final int orderedQty;
    private final BigDecimal unitPrice;
    private final BigDecimal baselinePrice;
    private final BigDecimal lineTotal;

    public PurchaseOrderItemResponse(UUID poItemId,
                                     UUID productId,
                                     int orderedQty,
                                     BigDecimal unitPrice,
                                     BigDecimal baselinePrice,
                                     BigDecimal lineTotal) {
        this.poItemId = poItemId;
        this.productId = productId;
        this.orderedQty = orderedQty;
        this.unitPrice = unitPrice;
        this.baselinePrice = baselinePrice;
        this.lineTotal = lineTotal;
    }

    public static PurchaseOrderItemResponse from(PurchaseOrderItem item) {
        return new PurchaseOrderItemResponse(
                item.getPoItemId(),
                item.getProductId(),
                item.getOrderedQty(),
                item.getUnitPrice(),
                item.getBaselinePrice(),
                item.getLineTotal()
        );
    }

    public UUID getPoItemId() {
        return poItemId;
    }

    public UUID getProductId() {
        return productId;
    }

    public int getOrderedQty() {
        return orderedQty;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getBaselinePrice() {
        return baselinePrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
