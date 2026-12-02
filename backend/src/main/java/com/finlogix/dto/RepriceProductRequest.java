package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Request DTO for updating a product's selling price while resolving price
 * spike alerts.
 */
public class RepriceProductRequest {

    private BigDecimal newSellingPrice;

    public RepriceProductRequest() {
    }

    public RepriceProductRequest(BigDecimal newSellingPrice) {
        this.newSellingPrice = newSellingPrice;
    }

    public BigDecimal getNewSellingPrice() {
        return newSellingPrice;
    }

    public void setNewSellingPrice(BigDecimal newSellingPrice) {
        this.newSellingPrice = newSellingPrice;
    }
}
