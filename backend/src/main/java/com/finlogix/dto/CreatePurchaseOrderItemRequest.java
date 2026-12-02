package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Line item input for creating a Purchase Order.
 */
public class CreatePurchaseOrderItemRequest {

    private UUID productId;
    private int orderedQty;
    private BigDecimal unitPrice;
    private BigDecimal baselinePrice;

    public CreatePurchaseOrderItemRequest() {
    }

    public CreatePurchaseOrderItemRequest(UUID productId,
                                          int orderedQty,
                                          BigDecimal unitPrice,
                                          BigDecimal baselinePrice) {
        this.productId = productId;
        this.orderedQty = orderedQty;
        this.unitPrice = unitPrice;
        this.baselinePrice = baselinePrice;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public int getOrderedQty() {
        return orderedQty;
    }

    public void setOrderedQty(int orderedQty) {
        this.orderedQty = orderedQty;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getBaselinePrice() {
        return baselinePrice;
    }

    public void setBaselinePrice(BigDecimal baselinePrice) {
        this.baselinePrice = baselinePrice;
    }
}
