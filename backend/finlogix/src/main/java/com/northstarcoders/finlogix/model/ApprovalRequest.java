package com.northstarcoders.finlogix.model;

import com.northstarcoders.finlogix.model.enums.ApprovalEntityType;
import com.northstarcoders.finlogix.model.enums.ApprovalStatus;
import com.northstarcoders.finlogix.model.enums.ApprovalTriggerReason;

import java.time.LocalDateTime;

public class ApprovalRequest {
    private long approvalId;
    private ApprovalEntityType entityType;
    private long entityId;
    private ApprovalTriggerReason triggerReason;
    private long requestedBy;
    private Long reviewedBy; // Nullable, as it may not be reviewed yet
    private ApprovalStatus status = ApprovalStatus.PENDING;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt; // Nullable, as it may not be reviewed yet

    public long getApprovalId() {
        return approvalId;
    }

    public void setApprovalId(long approvalId) {
        this.approvalId = approvalId;
    }

    public ApprovalEntityType getEntityType() {
        return entityType;
    }

    public void setEntityType(ApprovalEntityType entityType) {
        this.entityType = entityType;
    }

    public long getEntityId() {
        return entityId;
    }

    public void setEntityId(long entityId) {
        this.entityId = entityId;
    }

    public ApprovalTriggerReason getTriggerReason() {
        return triggerReason;
    }

    public void setTriggerReason(ApprovalTriggerReason triggerReason) {
        this.triggerReason = triggerReason;
    }

    public long getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(long requestedBy) {
        this.requestedBy = requestedBy;
    }

    public Long getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(Long reviewedBy) {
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

}
