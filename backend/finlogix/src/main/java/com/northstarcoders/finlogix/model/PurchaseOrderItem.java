package com.northstarcoders.finlogix.model;

import java.math.BigDecimal;

public class PurchaseOrderItem {
    private long poItemId;
    private long poId;
    private long productId;
    private int orderedQuantity;
    private BigDecimal unitPrice;
    private BigDecimal baselinePrice;
    private BigDecimal lineTotal;

    public long getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(long poItemId) {
        this.poItemId = poItemId;
    }

    public long getPoId() {
        return poId;
    }

    public void setPoId(long poId) {
        this.poId = poId;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public int getOrderedQuantity() {
        return orderedQuantity;
    }

    public void setOrderedQuantity(int orderedQuantity) {
        this.orderedQuantity = orderedQuantity;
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

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
}
