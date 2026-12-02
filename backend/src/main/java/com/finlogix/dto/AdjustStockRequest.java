package com.finlogix.dto;

/**
 * Request DTO for adjusting single-shop inventory quantity by a signed
 * {@code delta}.
 */
public class AdjustStockRequest {

    private int delta;

    public AdjustStockRequest() {
    }

    public AdjustStockRequest(int delta) {
        this.delta = delta;
    }

    public int getDelta() {
        return delta;
    }

    public void setDelta(int delta) {
        this.delta = delta;
    }
}
