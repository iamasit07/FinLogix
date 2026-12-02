package com.finlogix.beans;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code sales_order_items}.
 * Note: {@code lineTotal} is PostgreSQL {@code GENERATED ALWAYS AS (quantity * unit_selling_price) STORED}.
 */
public class SalesOrderItem {

    private UUID orderItemId;
    private UUID orderId;
    private UUID productId;
    private int quantity;
    private BigDecimal unitSellingPrice;
    private BigDecimal unitCostSnapshot;
    private BigDecimal lineTotal;

    public SalesOrderItem() {
    }

    public SalesOrderItem(UUID orderItemId,
                          UUID orderId,
                          UUID productId,
                          int quantity,
                          BigDecimal unitSellingPrice,
                          BigDecimal unitCostSnapshot,
                          BigDecimal lineTotal) {
        this.orderItemId = orderItemId;
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
        this.unitSellingPrice = unitSellingPrice;
        this.unitCostSnapshot = unitCostSnapshot;
        this.lineTotal = lineTotal;
    }

    public UUID getOrderItemId() {
        return orderItemId;
    }

    public void setOrderItemId(UUID orderItemId) {
        this.orderItemId = orderItemId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitSellingPrice() {
        return unitSellingPrice;
    }

    public void setUnitSellingPrice(BigDecimal unitSellingPrice) {
        this.unitSellingPrice = unitSellingPrice;
    }

    public BigDecimal getUnitCostSnapshot() {
        return unitCostSnapshot;
    }

    public void setUnitCostSnapshot(BigDecimal unitCostSnapshot) {
        this.unitCostSnapshot = unitCostSnapshot;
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
        if (!(o instanceof SalesOrderItem that)) {
            return false;
        }
        return Objects.equals(orderItemId, that.orderItemId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(orderItemId);
    }
}
