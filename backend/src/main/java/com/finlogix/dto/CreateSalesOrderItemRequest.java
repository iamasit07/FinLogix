package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Line item input for creating a Sales Order.
 */
public class CreateSalesOrderItemRequest {

    private UUID productId;
    private int quantity;
    private BigDecimal unitSellingPrice;

    public CreateSalesOrderItemRequest() {
    }

    public CreateSalesOrderItemRequest(UUID productId, int quantity, BigDecimal unitSellingPrice) {
        this.productId = productId;
        this.quantity = quantity;
        this.unitSellingPrice = unitSellingPrice;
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
}
