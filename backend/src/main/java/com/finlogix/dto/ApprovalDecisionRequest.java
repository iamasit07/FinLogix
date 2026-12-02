package com.finlogix.dto;

import com.finlogix.enums.ApprovalStatus;

/**
 * Request DTO for approving or rejecting an {@code approval_requests} queue
 * item.
 */
public class ApprovalDecisionRequest {

    private ApprovalStatus decision;
    private String remarks;

    public ApprovalDecisionRequest() {
    }

    public ApprovalDecisionRequest(ApprovalStatus decision, String remarks) {
        this.decision = decision;
        this.remarks = remarks;
    }

    public ApprovalStatus getDecision() {
        return decision;
    }

    public void setDecision(ApprovalStatus decision) {
        this.decision = decision;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
