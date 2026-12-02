package com.finlogix.beans;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code purchase_order_items}.
 * Note: {@code lineTotal} is PostgreSQL {@code GENERATED ALWAYS AS (ordered_qty * unit_price) STORED}.
 */
public class PurchaseOrderItem {

    private UUID poItemId;
    private UUID poId;
    private UUID productId;
    private int orderedQty;
    private BigDecimal unitPrice;
    private BigDecimal baselinePrice;
    private BigDecimal lineTotal;

    public PurchaseOrderItem() {
    }

    public PurchaseOrderItem(UUID poItemId,
                             UUID poId,
                             UUID productId,
                             int orderedQty,
                             BigDecimal unitPrice,
                             BigDecimal baselinePrice,
                             BigDecimal lineTotal) {
        this.poItemId = poItemId;
        this.poId = poId;
        this.productId = productId;
        this.orderedQty = orderedQty;
        this.unitPrice = unitPrice;
        this.baselinePrice = baselinePrice;
        this.lineTotal = lineTotal;
    }

    public UUID getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(UUID poItemId) {
        this.poItemId = poItemId;
    }

    public UUID getPoId() {
        return poId;
    }

    public void setPoId(UUID poId) {
        this.poId = poId;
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

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PurchaseOrderItem that)) {
            return false;
        }
        return Objects.equals(poItemId, that.poItemId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(poItemId);
    }
}
