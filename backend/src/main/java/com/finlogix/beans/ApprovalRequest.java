package com.finlogix.beans;

import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code approval_requests}.
 */
public class ApprovalRequest {

    private UUID approvalId;
    private ApprovalEntityType entityType;
    private UUID entityId;
    private String displayRef;
    private ApprovalTriggerReason triggerReason;
    private String thresholdText;
    private BigDecimal amountValue = BigDecimal.ZERO;
    private UUID requestedBy;
    private UUID reviewedBy;
    private ApprovalStatus status = ApprovalStatus.PENDING;
    private String remarks;
    private OffsetDateTime createdAt;
    private OffsetDateTime reviewedAt;

    public ApprovalRequest() {
    }

    public ApprovalRequest(UUID approvalId,
                           ApprovalEntityType entityType,
                           UUID entityId,
                           String displayRef,
                           ApprovalTriggerReason triggerReason,
                           String thresholdText,
                           BigDecimal amountValue,
                           UUID requestedBy,
                           UUID reviewedBy,
                           ApprovalStatus status,
                           String remarks,
                           OffsetDateTime createdAt,
                           OffsetDateTime reviewedAt) {
        this.approvalId = approvalId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.displayRef = displayRef;
        this.triggerReason = triggerReason;
        this.thresholdText = thresholdText;
        this.amountValue = amountValue;
        this.requestedBy = requestedBy;
        this.reviewedBy = reviewedBy;
        this.status = status;
        this.remarks = remarks;
        this.createdAt = createdAt;
        this.reviewedAt = reviewedAt;
    }

    public UUID getApprovalId() {
        return approvalId;
    }

    public void setApprovalId(UUID approvalId) {
        this.approvalId = approvalId;
    }

    public ApprovalEntityType getEntityType() {
        return entityType;
    }

    public void setEntityType(ApprovalEntityType entityType) {
        this.entityType = entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public void setEntityId(UUID entityId) {
        this.entityId = entityId;
    }

    public String getDisplayRef() {
        return displayRef;
    }

    public void setDisplayRef(String displayRef) {
        this.displayRef = displayRef;
    }

    public ApprovalTriggerReason getTriggerReason() {
        return triggerReason;
    }

    public void setTriggerReason(ApprovalTriggerReason triggerReason) {
        this.triggerReason = triggerReason;
    }

    public String getThresholdText() {
        return thresholdText;
    }

    public void setThresholdText(String thresholdText) {
        this.thresholdText = thresholdText;
    }

    public BigDecimal getAmountValue() {
        return amountValue;
    }

    public void setAmountValue(BigDecimal amountValue) {
        this.amountValue = amountValue;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(UUID requestedBy) {
        this.requestedBy = requestedBy;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(UUID reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public ApprovalStatus getStatus() {
        return status;
    }

    public void setStatus(ApprovalStatus status) {
        this.status = status;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(OffsetDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ApprovalRequest that)) {
            return false;
        }
        return Objects.equals(approvalId, that.approvalId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(approvalId);
    }
}
