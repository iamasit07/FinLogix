package com.finlogix.dto;

/**
 * Request DTO for cancelling a Purchase Order with a mandatory reason.
 */
public class CancelPurchaseOrderRequest {

    private String cancelReason;

    public CancelPurchaseOrderRequest() {
    }

    public CancelPurchaseOrderRequest(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }
}
