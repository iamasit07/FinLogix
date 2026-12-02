package com.finlogix.dto;

/**
 * Optional remarks payload when approving or rejecting a Purchase Order.
 */
public class PoDecisionRequest {

    private String remarks;

    public PoDecisionRequest() {
    }

    public PoDecisionRequest(String remarks) {
        this.remarks = remarks;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
