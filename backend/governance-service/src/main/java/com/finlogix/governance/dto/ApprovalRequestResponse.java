package com.finlogix.governance.dto;

import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.governance.entity.ApprovalRequestEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a governance approval queue item.
 */
public record ApprovalRequestResponse(
        UUID approvalId,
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

    public static ApprovalRequestResponse from(ApprovalRequestEntity entity) {
        return new ApprovalRequestResponse(
                entity.getApprovalId(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getDisplayRef(),
                entity.getTriggerReason(),
                entity.getThresholdText(),
                entity.getAmountValue(),
                entity.getRequestedBy(),
                entity.getReviewedBy(),
                entity.getStatus(),
                entity.getRemarks(),
                entity.getCreatedAt(),
                entity.getReviewedAt());
    }
}
