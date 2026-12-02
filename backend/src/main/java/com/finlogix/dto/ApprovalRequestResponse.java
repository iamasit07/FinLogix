package com.finlogix.dto;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a governance approval queue item.
 */
public class ApprovalRequestResponse {

    private final UUID approvalId;
    private final ApprovalEntityType entityType;
    private final UUID entityId;
    private final String displayRef;
    private final ApprovalTriggerReason triggerReason;
    private final String thresholdText;
    private final BigDecimal amountValue;
    private final UUID requestedBy;
    private final UUID reviewedBy;
    private final ApprovalStatus status;
    private final String remarks;
    private final OffsetDateTime createdAt;
    private final OffsetDateTime reviewedAt;

    public ApprovalRequestResponse(UUID approvalId,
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

    public static ApprovalRequestResponse from(ApprovalRequest req) {
        return new ApprovalRequestResponse(
                req.getApprovalId(),
                req.getEntityType(),
                req.getEntityId(),
                req.getDisplayRef(),
                req.getTriggerReason(),
                req.getThresholdText(),
                req.getAmountValue(),
                req.getRequestedBy(),
                req.getReviewedBy(),
                req.getStatus(),
                req.getRemarks(),
                req.getCreatedAt(),
                req.getReviewedAt()
        );
    }

    public UUID getApprovalId() {
        return approvalId;
    }

    public ApprovalEntityType getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getDisplayRef() {
        return displayRef;
    }

    public ApprovalTriggerReason getTriggerReason() {
        return triggerReason;
    }

    public String getThresholdText() {
        return thresholdText;
    }

    public BigDecimal getAmountValue() {
        return amountValue;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public ApprovalStatus getStatus() {
        return status;
    }

    public String getRemarks() {
        return remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getReviewedAt() {
        return reviewedAt;
    }
}
